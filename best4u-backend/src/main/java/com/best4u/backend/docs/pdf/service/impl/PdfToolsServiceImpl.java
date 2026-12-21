package com.best4u.backend.docs.pdf.service.impl;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.docs.DocsLimits;
import com.best4u.backend.docs.pdf.service.PdfToolsService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.multipdf.Splitter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class PdfToolsServiceImpl implements PdfToolsService {

    private final DocsLimits limits;

    public PdfToolsServiceImpl(DocsLimits limits) {
        this.limits = limits;
    }

    @Override
    public byte[] mergePdfs(List<MultipartFile> files) throws IOException {
        if (files.size() > DocsLimits.MAX_MERGE_FILES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can merge up to " + DocsLimits.MAX_MERGE_FILES + " PDFs at a time.");
        }
        int totalPages = 0;
        for (MultipartFile f : files) {
            validatePdf(f);
            totalPages += pageCount(f);
            if (totalPages > DocsLimits.MAX_MERGE_TOTAL_PAGES) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "These PDFs have too many pages together (limit " + DocsLimits.MAX_MERGE_TOTAL_PAGES + ").");
            }
        }
        return limits.run(() -> {
            try {
                return doMerge(files);
            } catch (IOException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "One of the files could not be read as a PDF.");
            }
        });
    }

    private byte[] doMerge(List<MultipartFile> files) throws IOException {
        PDFMergerUtility merger = new PDFMergerUtility();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        merger.setDestinationStream(out);

        for (MultipartFile file : files) {
            validatePdf(file);
            merger.addSource(new RandomAccessReadBuffer(file.getInputStream()));
        }

        merger.mergeDocuments(IOUtils.createMemoryOnlyStreamCache());
        return out.toByteArray();
    }

    @Override
    public byte[] splitPdfToZip(MultipartFile file) throws IOException {
        validatePdf(file);
        if (pageCount(file) > DocsLimits.MAX_PDF_PAGES) throw tooManyPages();
        return limits.run(() -> {
            try {
                return doSplit(file);
            } catch (IOException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "That file could not be read as a PDF.");
            }
        });
    }

    private byte[] doSplit(MultipartFile file) throws IOException {
        try (PDDocument document = Loader.loadPDF(file.getBytes())) {
            Splitter splitter = new Splitter();
            List<PDDocument> pages = splitter.split(document);

            ByteArrayOutputStream zipOut = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(zipOut)) {
                int pageNum = 1;
                for (PDDocument page : pages) {
                    ByteArrayOutputStream pageOut = new ByteArrayOutputStream();
                    page.save(pageOut);
                    page.close();
                    zos.putNextEntry(new ZipEntry("page-" + pageNum + ".pdf"));
                    zos.write(pageOut.toByteArray());
                    zos.closeEntry();
                    pageNum++;
                }
            }
            return zipOut.toByteArray();
        }
    }

    @Override
    public byte[] compressPdf(MultipartFile file, float quality, float dpi) throws IOException {
        validatePdf(file);
        // Every page is re-rendered as a bitmap, so check page count AND each page's rendered size first.
        try (PDDocument probe = Loader.loadPDF(file.getBytes())) {
            if (probe.getNumberOfPages() > DocsLimits.MAX_PDF_PAGES) throw tooManyPages();
            for (PDPage p : probe.getPages()) {
                PDRectangle box = p.getMediaBox();
                double px = (double) box.getWidth() * dpi / 72.0 * box.getHeight() * dpi / 72.0;
                if (px > DocsLimits.MAX_RENDER_PIXELS_PER_PAGE) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "A page in this PDF is too large to compress.");
                }
            }
        }
        return limits.run(() -> {
            try {
                return doCompress(file, quality, dpi);
            } catch (IOException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "That file could not be read as a PDF.");
            }
        });
    }

    private byte[] doCompress(MultipartFile file, float quality, float dpi) throws IOException {
        try (PDDocument original = Loader.loadPDF(file.getBytes());
             PDDocument compressed = new PDDocument()) {

            PDFRenderer renderer = new PDFRenderer(original);
            for (int i = 0; i < original.getNumberOfPages(); i++) {
                BufferedImage rendered = renderer.renderImageWithDPI(i, dpi, ImageType.RGB);
                PDRectangle size = original.getPage(i).getMediaBox();
                PDPage newPage = new PDPage(size);
                compressed.addPage(newPage);
                PDImageXObject pdImage = JPEGFactory.createFromImage(compressed, rendered, quality);
                try (PDPageContentStream contentStream = new PDPageContentStream(compressed, newPage)) {
                    contentStream.drawImage(pdImage, 0, 0, size.getWidth(), size.getHeight());
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            compressed.save(out);
            return out.toByteArray();
        }
    }

    @Override
    public float[] resolveCompressionSettings(String level) {
        return switch (level.toLowerCase()) {
            case "high" -> new float[]{0.3f, 96f};
            case "low" -> new float[]{0.8f, 200f};
            default -> new float[]{0.5f, 150f};
        };
    }

    @Override
    public void validateMergeInput(List<MultipartFile> files) {
        if (files == null || files.size() < 2) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Upload at least two PDF files to merge.");
        }
    }

    private void validatePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That file appears to be empty.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.equals("application/pdf")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\"" + file.getOriginalFilename() + "\" isn't a PDF file.");
        }
        // The Content-Type header is written by the client, so check the file itself starts like a PDF.
        try (var in = file.getInputStream()) {
            byte[] head = in.readNBytes(5);
            if (head.length < 5 || head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F' || head[4] != '-') {
                throw new ApiException(HttpStatus.BAD_REQUEST, "\"" + file.getOriginalFilename() + "\" isn't a valid PDF file.");
            }
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "That file could not be read.");
        }
    }

    private int pageCount(MultipartFile file) {
        try (PDDocument d = Loader.loadPDF(file.getBytes())) {
            return d.getNumberOfPages();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "\"" + file.getOriginalFilename() + "\" could not be read as a PDF.");
        }
    }

    private static ApiException tooManyPages() {
        return new ApiException(HttpStatus.BAD_REQUEST, "This PDF has too many pages (limit " + DocsLimits.MAX_PDF_PAGES + ").");
    }
}

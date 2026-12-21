package com.best4u.backend.docs;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.docs.image.service.impl.ImageToolsServiceImpl;
import com.best4u.backend.docs.pdf.service.impl.PdfToolsServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocsLimitsTest {
    final DocsLimits limits = new DocsLimits(3);
    final ImageToolsServiceImpl images = new ImageToolsServiceImpl(limits);
    final PdfToolsServiceImpl pdfs = new PdfToolsServiceImpl(limits);

    static MockMultipartFile png(int w, int h) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "png", out);
        return new MockMultipartFile("file", "x.png", "image/png", out.toByteArray());
    }

    interface Call { void run() throws Exception; }

    int status(Call r) {
        return assertThrows(ApiException.class, r::run).getStatus().value();
    }

    @Test void normalImageIsConverted() throws Exception {
        assertTrue(images.processImage(png(200, 100), "jpg", 80, 100).length > 0);
    }
    @Test void imageWiderThanTheLimitIsRejectedBeforeDecoding() throws Exception {
        var wide = png(DocsLimits.MAX_IMAGE_SIDE + 1, 1); // tiny file, huge declared width
        assertEquals(400, status(() -> images.processImage(wide, "jpg", 80, null)));
    }
    @Test void imageWithTooManyPixelsIsRejected() throws Exception {
        var big = png(8000, 6000); // 48 megapixels
        assertEquals(400, status(() -> images.processImage(big, "png", 80, null)));
    }
    @Test void badQualityWidthAndFormatAreRejected() throws Exception {
        var ok = png(50, 50);
        assertEquals(400, status(() -> images.processImage(ok, "jpg", 0, null)));
        assertEquals(400, status(() -> images.processImage(ok, "jpg", 101, null)));
        assertEquals(400, status(() -> images.processImage(ok, "jpg", 80, 5)));
        assertEquals(400, status(() -> images.processImage(ok, "jpg", 80, 100000)));
        assertEquals(400, status(() -> images.processImage(ok, "tiff", 80, null)));
    }
    @Test void aFileClaimingToBeAnImageButNotOneIsRejected() {
        var fake = new MockMultipartFile("file", "x.png", "image/png", "not an image".getBytes());
        assertEquals(400, status(() -> images.processImage(fake, "jpg", 80, null)));
    }
    @Test void pdfContentTypeAloneIsNotTrusted() {
        var fake = new MockMultipartFile("file", "x.pdf", "application/pdf", "hello".getBytes());
        assertEquals(400, status(() -> pdfs.compressPdf(fake, 0.5f, 150f)));
        assertEquals(400, status(() -> pdfs.splitPdfToZip(fake)));
    }
    @Test void mergingTooManyFilesIsRejected() {
        var f = new MockMultipartFile("files", "a.pdf", "application/pdf", "%PDF-1.4".getBytes());
        var many = java.util.Collections.nCopies(DocsLimits.MAX_MERGE_FILES + 1, (org.springframework.web.multipart.MultipartFile) f);
        assertEquals(400, status(() -> pdfs.mergePdfs(List.copyOf(many))));
    }
    @Test void onlyAFewJobsRunAtOnce() {
        var one = new DocsLimits(1);
        int status = status(() -> one.run(() -> one.run(() -> "inner"))); // nested = a second job while the first runs
        assertEquals(429, status);
        assertEquals("ok", one.run(() -> "ok")); // the slot is released afterwards
    }
}

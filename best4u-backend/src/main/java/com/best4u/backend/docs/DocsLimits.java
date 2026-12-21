package com.best4u.backend.docs;

import com.best4u.backend.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

/**
 * Guard rails for the public file tools. They are open to anyone, and image/PDF decoding is
 * memory- and CPU-hungry (a 30 KB PNG can declare 30000x30000 pixels), so every request is checked
 * BEFORE the expensive work starts, and only a few jobs may run at the same time.
 */
@Component
public class DocsLimits {
    public static final long MAX_IMAGE_PIXELS = 40_000_000L;   // about 7000 x 5700
    public static final int MAX_IMAGE_SIDE = 12_000;
    public static final int MIN_RESIZE_WIDTH = 16;
    public static final int MAX_RESIZE_WIDTH = 8_000;
    public static final int MAX_PDF_PAGES = 100;
    public static final int MAX_MERGE_FILES = 10;
    public static final int MAX_MERGE_TOTAL_PAGES = 300;
    public static final long MAX_RENDER_PIXELS_PER_PAGE = 25_000_000L; // for compress (re-rendering pages)

    private final Semaphore slots;

    public DocsLimits() {
        this(3);
    }

    DocsLimits(int concurrentJobs) {
        this.slots = new Semaphore(concurrentJobs);
    }

    /** Runs the work if a slot is free; otherwise answers 429 straight away instead of queueing. */
    public <T> T run(Supplier<T> work) {
        if (!slots.tryAcquire()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "The file tools are busy right now. Please try again in a moment.");
        }
        try {
            return work.get();
        } finally {
            slots.release();
        }
    }

    public static void checkImageSize(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read this file as an image.");
        }
        if (width > MAX_IMAGE_SIDE || height > MAX_IMAGE_SIDE || (long) width * height > MAX_IMAGE_PIXELS) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This image is too large (" + width + " x " + height + " pixels). The limit is about "
                            + (MAX_IMAGE_PIXELS / 1_000_000) + " megapixels and " + MAX_IMAGE_SIDE + " pixels on a side.");
        }
    }
}

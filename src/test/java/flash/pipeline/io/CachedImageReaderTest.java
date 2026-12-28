package flash.pipeline.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import ij.IJ;
import ij.ImagePlus;
import ij.process.ByteProcessor;
import java.io.File;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** A .bfmemo cache file remembers where its image was; the image may since have moved or been copied. */
public class CachedImageReaderTest {
    @Rule public final TemporaryFolder tmp = new TemporaryFolder();

    private static File image(File folder, int value) {
        ByteProcessor ip = new ByteProcessor(16, 16);
        ip.setValue(value);
        ip.fill();
        File f = new File(folder, "a.tif");
        assertTrue(IJ.saveAsTiff(new ImagePlus("a", ip), f.getPath()));
        return f;
    }

    private static int firstPixel(File f, boolean expectCached) throws Exception {
        try (CachedImageReader reader = new CachedImageReader(0L)) {
            reader.setId(f.getAbsolutePath());
            assertEquals("read from the cache", expectCached, reader.isLoadedFromMemo());
            return reader.openBytes(0)[0];
        }
    }

    @Test
    public void onlyACacheFileForThisImageIsUsed() throws Exception {
        File image = image(tmp.newFolder("p"), 1);
        File memo = tmp.newFile("m.bfmemo");
        assertTrue(memo.setLastModified(image.lastModified() + 5000));
        assertTrue(CachedImageReader.describes(image.getPath(), image, memo));
        assertFalse(CachedImageReader.describes(new File(tmp.getRoot(), "old/a.tif").getPath(), image, memo));
        assertFalse(CachedImageReader.describes(null, image, memo));
        assertTrue(memo.setLastModified(image.lastModified() - 5000));   // the image was replaced later
        assertFalse(CachedImageReader.describes(image.getPath(), image, memo));
    }

    @Test
    public void movedAndCopiedProjectsReadTheirOwnImages() throws Exception {
        File one = tmp.newFolder("one");
        File first = image(one, 7);
        assertEquals(7, firstPixel(first, false));
        File memo = new File(one, ".a.tif.bfmemo");
        assumeTrue("Bio-Formats writes cache files under Java 8 (Fiji's) only", memo.isFile());
        assertEquals("an unmoved image still uses the cache", 7, firstPixel(first, true));

        File two = new File(tmp.getRoot(), "two");
        assertTrue(one.renameTo(two));
        assertEquals(7, firstPixel(new File(two, "a.tif"), false));
        assertEquals("the new place gets its own cache file", 7, firstPixel(new File(two, "a.tif"), true));

        File three = tmp.newFolder("three");                             // a copy whose image was then changed
        File copy = image(three, 9);
        File copiedMemo = new File(three, ".a.tif.bfmemo");
        Files.copy(new File(two, ".a.tif.bfmemo").toPath(), copiedMemo.toPath());
        assertTrue(copiedMemo.setLastModified(copy.lastModified() + 5000));
        assertEquals(9, firstPixel(copy, false));
    }
}

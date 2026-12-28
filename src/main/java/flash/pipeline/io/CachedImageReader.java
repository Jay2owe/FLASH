package flash.pipeline.io;

import java.io.File;
import java.io.IOException;
import loci.formats.FormatException;
import loci.formats.IFormatReader;
import loci.formats.ImageReader;
import loci.formats.Memoizer;

/**
 * Bio-Formats reader that keeps its hidden {@code .bfmemo} cache file beside each image, and ignores
 * a cache file that no longer describes that image.
 *
 * <p>A cache file stores the full path of the image it was made from and never checks it. After a
 * project folder is moved, the plain {@link Memoizer} fails to open the image; after it is copied,
 * it reads the original image instead of the copy, with no error.
 */
public class CachedImageReader extends Memoizer {
    private File image;

    public CachedImageReader() {
        super(new ImageReader());
    }

    CachedImageReader(long minimumElapsed) {
        super(new ImageReader(), minimumElapsed);
    }

    @Override
    public void setId(String id) throws FormatException, IOException {
        image = new File(id).getAbsoluteFile();
        super.setId(id);
    }

    @Override
    public IFormatReader loadMemo() throws IOException, FormatException {
        IFormatReader cached = super.loadMemo();
        if (cached == null || image == null) return cached;
        File memo = getMemoFile(image.getPath());
        if (describes(cached.getCurrentFile(), image, memo)) return cached;
        deleteQuietly(memo);   // so a correct one can be saved in its place
        return null;
    }

    static boolean describes(String cachedPath, File image, File memo) {
        return cachedPath != null
                && new File(cachedPath).getAbsoluteFile().equals(image)
                && memo != null
                && image.lastModified() <= memo.lastModified();
    }
}

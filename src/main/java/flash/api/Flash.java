package flash.api;

import flash.pipeline.image.ThreadSafeMeasure;
import flash.pipeline.io.CsvSupport;
import ij.ImagePlus;
import ij.io.Opener;
import ij.measure.ResultsTable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Numerical whole-image measurements. No active window, plots or project settings required. */
public final class Flash {
    private Flash() {}

    /** Measure all grayscale planes, ignoring any active selection. Coordinates start at one. */
    public static IntensityResult measureIntensity(ImagePlus image) {
        List<Measurement> rows = new ArrayList<>();
        measure(image, image.getTitle(), rows);
        return new IntensityResult(rows);
    }

    /** Measure TIFF files directly inside a folder, in filename order. Fail on unreadable input. */
    public static IntensityResult runIntensityPipeline(File folder) throws IOException {
        File[] files = folder.listFiles(file -> {
            String name = file.getName().toLowerCase(Locale.ROOT);
            return file.isFile() && (name.endsWith(".tif") || name.endsWith(".tiff"));
        });
        if (files == null || files.length == 0) {
            throw new IOException("Expected a readable folder containing TIFF images: " + folder);
        }
        Arrays.sort(files, Comparator.comparing(File::getName));
        List<Measurement> rows = new ArrayList<>();
        for (File file : files) {
            Opener opener = new Opener();
            opener.setSilentMode(true);
            ImagePlus image = opener.openImage(file.getAbsolutePath());
            if (image == null) throw new IOException("Cannot read " + file);
            try {
                measure(image, file.getName(), rows);
            } finally {
                image.flush();
            }
        }
        return new IntensityResult(rows);
    }

    private static void measure(ImagePlus image, String source, List<Measurement> rows) {
        if (image.getBitDepth() == 24 || image.getStackSize() == 0) {
            throw new IllegalArgumentException("Expected grayscale planes for " + source);
        }
        for (int t = 1; t <= image.getNFrames(); t++) {
            for (int z = 1; z <= image.getNSlices(); z++) {
                for (int c = 1; c <= image.getNChannels(); c++) {
                    int plane = image.getStackIndex(c, z, t);
                    double density = ThreadSafeMeasure.measureIntegratedDensity(image, plane, null);
                    rows.add(new Measurement(source, c, z, t, density));
                }
            }
        }
    }

    /** One plane. Integrated density is the mean intensity times calibrated area. */
    public static final class Measurement {
        public final String image;
        public final int channel;
        public final int z;
        public final int frame;
        public final double integratedDensity;

        private Measurement(String image, int channel, int z, int frame, double density) {
            this.image = image;
            this.channel = channel;
            this.z = z;
            this.frame = frame;
            this.integratedDensity = density;
        }
    }

    /** Immutable rows. Each table conversion returns a new, independent ImageJ table. */
    public static final class IntensityResult {
        public final List<Measurement> rows;

        private IntensityResult(List<Measurement> rows) {
            this.rows = Collections.unmodifiableList(rows);
        }

        public ResultsTable toTable() {
            ResultsTable table = new ResultsTable();
            for (Measurement row : rows) {
                table.incrementCounter();
                table.addValue("Image", row.image);
                table.addValue("Channel", row.channel);
                table.addValue("z", row.z);
                table.addValue("Frame", row.frame);
                table.addValue("IntDen_Unfiltered", row.integratedDensity);
            }
            return table;
        }

        /** Write a UTF-8 CSV using the same columns as toTable(). Replaces an existing file. */
        public void toCsv(File output) throws IOException {
            CsvSupport.writeAtomically(output, writer -> {
                writer.println("Image,Channel,z,Frame,IntDen_Unfiltered");
                for (Measurement row : rows) {
                    writer.println(CsvSupport.escapeField(row.image) + "," + row.channel + ","
                            + row.z + "," + row.frame + "," + row.integratedDensity);
                }
            });
        }
    }
}

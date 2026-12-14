package flash.api;

import flash.pipeline.image.ThreadSafeMeasure;
import flash.pipeline.FLASH_Pipeline;
import flash.pipeline.cli.CLIConfig;
import flash.pipeline.cli.CLIArgumentParser;
import flash.pipeline.objects.ObjectsCounter3DWrapper;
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

    /** Project stages in FLASH execution order. */
    public enum Step {
        CONFIGURE("run_bin"), REGIONS("run_roi"), DECONVOLVE("run_deconv"),
        PRESENTATION("run_split"), OBJECTS("run_3d"), SPATIAL("run_spatial"),
        LINE_DISTANCE("run_distance"), INTENSITY("run_intensity"),
        AGGREGATE("run_aggregate"), STATISTICS("run_statistics"), EXCEL("run_excel"),
        SPECTRAL("run_spectral_decontamination"), FIGURE("run_repfig");

        public final String flag;
        Step(String flag) { this.flag = flag; }
    }

    /** Run explicit project stages in FLASH order. Skip existing outputs and disable implicit aggregation. */
    public static PipelineResult runPipeline(File project, Step... steps) {
        return runPipeline(project, "", steps);
    }

    /** Extra settings use the same syntax as the FLASH macro. */
    public static synchronized PipelineResult runPipeline(File project, String settings, Step... steps) {
        CLIConfig config = projectConfig(project, settings, steps);
        List<String> failed = new FLASH_Pipeline().runConfiguredProject(config);
        return new PipelineResult(project.getAbsoluteFile(), failed);
    }

    static CLIConfig projectConfig(File project, String settings, Step... steps) {
        if (project == null || !project.isDirectory() || project.getAbsolutePath().contains("]")) {
            throw new IllegalArgumentException("Choose an existing project directory without ] in its path");
        }
        if (steps == null || steps.length == 0 || settings == null) {
            throw new IllegalArgumentException("Specify project settings and at least one stage");
        }
        if (CLIArgumentParser.hasCliOptions(settings)) {
            throw new IllegalArgumentException("Pass the project path separately");
        }
        StringBuilder options = new StringBuilder("dir=[").append(project.getAbsolutePath()).append("] ");
        java.util.EnumSet<Step> requested = java.util.EnumSet.noneOf(Step.class);
        for (Step step : steps) {
            if (step == null) throw new IllegalArgumentException("Missing project stage");
            if (requested.add(step)) options.append(step.flag).append(' ');
        }
        options.append("no_aggregate headless=true ").append(settings);
        if (!settings.matches("(?is).*(?:^|\\s)overwrite\\s*=.*")) options.append(" overwrite=skip");
        CLIConfig config = CLIArgumentParser.parse(options.toString());
        if (config == null || !config.isHeadless() || config.isAutoAggregate()
                || !sameDirectory(project, new File(config.getDirectory()))) {
            throw new IllegalArgumentException("Invalid project options. Check the ImageJ log.");
        }
        for (Step step : Step.values()) {
            if (config.getSelectedAnalyses()[step.ordinal()] != requested.contains(step)) {
                throw new IllegalArgumentException("Select stages through Step arguments only");
            }
        }
        return config;
    }

    private static boolean sameDirectory(File requested, File parsed) {
        try {
            return java.nio.file.Files.isSameFile(requested.toPath(), parsed.toPath());
        } catch (IOException e) {
            return false;
        }
    }

    /** Locations are conventional paths. Only the selected stages create files. */
    public static final class PipelineResult {
        public final File project, results, tables, images, records;
        public final List<String> failedStages;
        public final boolean success;

        private PipelineResult(File project, List<String> failed) {
            this.project = project;
            results = new File(project, "FLASH/Results");
            tables = new File(results, "Tables");
            images = new File(results, "Analysis Images");
            records = new File(results, "Run Records");
            failedStages = Collections.unmodifiableList(new ArrayList<>(failed));
            success = failedStages.isEmpty();
        }
    }

    /** Copy one channel and frame, preserving Z calibration and the original selection. */
    public static ImagePlus selectStack(ImagePlus image, int channel, int frame) {
        if (channel < 1 || channel > image.getNChannels() || frame < 1 || frame > image.getNFrames()
                || image.getBitDepth() == 24) {
            throw new IllegalArgumentException("Choose a valid one-based grayscale channel and frame");
        }
        ij.ImageStack stack = new ij.ImageStack(image.getWidth(), image.getHeight());
        ij.ImageStack source = image.getStack();
        for (int z = 1; z <= image.getNSlices(); z++) {
            int index = image.getStackIndex(channel, z, frame);
            stack.addSlice(source.getSliceLabel(index), source.getProcessor(index).duplicate());
        }
        ImagePlus selected = new ImagePlus(image.getTitle() + "-C" + channel + "-T" + frame, stack);
        selected.setCalibration(image.getCalibration().copy());
        return selected;
    }

    /** Count connected foreground in one grayscale stack. Size limits are in voxels. */
    public static ObjectResult countObjects(ImagePlus stack, int threshold) {
        return countObjects(stack, threshold, 1, Integer.MAX_VALUE, false, null);
    }

    /** Measure another aligned grayscale stack by passing it as redirect. */
    public static ObjectResult countObjects(ImagePlus stack, int threshold, int minVoxels,
                                            int maxVoxels, boolean excludeXYEdges, ImagePlus redirect) {
        requireStack(stack);
        if (redirect != null) requireStack(redirect);
        if (minVoxels < 1 || maxVoxels < minVoxels) {
            throw new IllegalArgumentException("Expected 1 <= minVoxels <= maxVoxels");
        }
        return new ObjectResult(new ObjectsCounter3DWrapper().runNative(stack, threshold,
                minVoxels, maxVoxels, excludeXYEdges, redirect, true, false));
    }

    /** Measure pre-labelled objects without repeating segmentation. */
    public static ObjectResult measureObjects(ImagePlus labels, ImagePlus redirect) {
        requireStack(labels);
        if (redirect != null) requireStack(redirect);
        return new ObjectResult(new ObjectsCounter3DWrapper().fromLabelImage(labels, redirect, true, false));
    }

    private static void requireStack(ImagePlus image) {
        if (image == null || image.getBitDepth() == 24 || image.getNChannels() != 1
                || image.getNFrames() != 1 || image.getStackSize() == 0) {
            throw new IllegalArgumentException("Select one grayscale channel and one time point");
        }
    }

    /** One row per object. Label IDs link the original measurements to the map. */
    public static final class ObjectResult {
        public final int count;
        public final ImagePlus labels;
        private final ResultsTable table;

        private ObjectResult(ObjectsCounter3DWrapper.Result result) {
            table = result.getStatistics();
            count = table.size();
            labels = result.getObjectsMap();
        }

        public ResultsTable toTable() {
            return (ResultsTable) table.clone();
        }

        /** Export the numeric object measurements without changing ImageJ display preferences. */
        public void toCsv(File output) throws IOException {
            CsvSupport.writeAtomically(output, writer -> {
                String[] headings = table.getHeadings();
                if (count == 0) {
                    writer.println("Label");
                    return;
                }
                writer.println(CsvSupport.joinRow(Arrays.asList(headings)));
                for (int i = 0; i < count; i++) {
                    List<String> values = new ArrayList<>();
                    for (String heading : headings) {
                        values.add(Double.toString(table.getValue(heading, i)));
                    }
                    writer.println(CsvSupport.joinRow(values));
                }
            });
        }
    }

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

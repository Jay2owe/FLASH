package flash.api;

import ij.ImagePlus;
import ij.ImageStack;
import ij.process.ByteProcessor;
import ij.process.ColorProcessor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class FlashTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void countPracticeObjectsAndRedirectSignal() throws Exception {
        ImagePlus demo = new ij.io.Opener().openImage("demo/data/Simulated-A01_LH_Demo.tif");
        ImagePlus[] channels = {Flash.selectStack(demo, 1, 1), Flash.selectStack(demo, 2, 1)};
        Flash.ObjectResult objects = Flash.countObjects(channels[0], 100);
        assertEquals(9, objects.count);
        assertNotNull(objects.labels);
        assertEquals(9, objects.toTable().size());
        assertTrue(objects.toTable().getValue("Mean", 0) >= 520);
        Flash.ObjectResult signal = Flash.measureObjects(objects.labels, channels[1]);
        assertEquals(9, signal.count);
        assertEquals(310, signal.toTable().getValue("Mean", 0), 26);
        assertEquals(objects.toTable().getValue("Label", 0), signal.toTable().getValue("Label", 0), 0);
        File csv = temp.newFile("objects.csv");
        signal.toCsv(csv);
        List<String> lines = Files.readAllLines(csv.toPath());
        assertEquals(10, lines.size());
        assertTrue(lines.get(0).contains("Label"));
        assertTrue(lines.get(0).contains("Mean"));
        assertEquals(9, Flash.countObjects(channels[0], 100, 1, 1000, true, null).count);
        Flash.ObjectResult empty = Flash.countObjects(channels[0], 600);
        assertEquals(0, empty.count);
        empty.toCsv(csv);
        assertEquals("Label", Files.readAllLines(csv.toPath()).get(0));
    }

    @Test(expected = IllegalArgumentException.class) public void requireSingleChannel() {
        Flash.countObjects(new ij.io.Opener().openImage("demo/data/Simulated-A01_LH_Demo.tif"), 100);
    }

    @Test(expected = IllegalArgumentException.class) public void requireSizeRange() {
        Flash.countObjects(new ImagePlus("bad", new ByteProcessor(2, 2)), 10, 3, 2, false, null);
    }

    @Test public void excludesSideButKeepsFirstSlice() {
        ImageStack stack = new ImageStack(7, 7);
        for (int z = 0; z < 5; z++) stack.addSlice(new ByteProcessor(7, 7));
        stack.getProcessor(1).set(3, 3, 200);
        stack.getProcessor(3).set(0, 3, 200);
        ImagePlus image = new ImagePlus("edges", stack);
        Flash.ObjectResult result = Flash.countObjects(image, 100, 1, 10, true, null);
        assertEquals(1, result.count);
        assertTrue(result.labels.getStack().getProcessor(1).getf(3, 3) > 0);
        assertEquals(0, result.labels.getStack().getProcessor(3).getf(0, 3), 0);
    }

    @Test public void overwriteNeedsExplicitOptIn() {
        assertEquals("Auto-Overwrite", Flash.projectConfig(temp.getRoot(), "overwrite=auto",
                Flash.Step.INTENSITY).getOverwriteBehavior());
        assertEquals("Skip Existing", Flash.projectConfig(temp.getRoot(), "note=[test overwrite=auto]",
                Flash.Step.INTENSITY).getOverwriteBehavior());
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsMisspelledOverwrite() {
        Flash.projectConfig(temp.getRoot(), "overwrite=skipp", Flash.Step.INTENSITY);
    }

    @Test public void eachStageMapsToOneMacroFlag() throws Exception {
        File project = temp.newFolder("study with spaces");
        for (Flash.Step step : Flash.Step.values()) {
            flash.pipeline.cli.CLIConfig config = Flash.projectConfig(project, "", step);
            assertEquals("Skip Existing", config.getOverwriteBehavior());
            assertFalse(config.isAutoAggregate());
            assertTrue(config.isHeadless());
            assertTrue(config.getSelectedAnalyses()[step.ordinal()]);
        }
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsImplicitStages() throws Exception {
        Flash.runPipeline(temp.getRoot(), "run_excel", Flash.Step.INTENSITY);
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsMissingStages() throws Exception {
        Flash.runPipeline(temp.getRoot());
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsProjectOverride() throws Exception {
        Flash.runPipeline(temp.getRoot(), "dir=[another]", Flash.Step.INTENSITY);
    }

    @Test public void matchesEveryDemoPlane() throws Exception {
        File data = new File("demo/data");
        Map<String, Double> expected = new HashMap<>();
        List<String> truth = Files.readAllLines(new File(data, "pixel_truth.csv").toPath());
        for (String line : truth.subList(1, truth.size())) {
            String[] f = line.split(",");
            expected.put(f[0] + ".tif/" + ("DAPI".equals(f[3]) ? 1 : 2) + "/" + f[4],
                    Double.parseDouble(f[5]));
        }
        assertEquals(120, expected.size());
        Flash.IntensityResult result = Flash.runIntensityPipeline(data);
        assertEquals(120, result.rows.size());
        for (Flash.Measurement row : result.rows) {
            assertEquals(1, row.frame);
            assertEquals(expected.remove(row.image + "/" + row.channel + "/" + row.z),
                    row.integratedDensity, 0.01);
        }
        assertTrue(expected.isEmpty());
        assertEquals(94937, result.toTable().getValue("IntDen_Unfiltered", 1), 0.01);
        File csv = temp.newFile("intensity.csv");
        result.toCsv(csv);
        List<String> lines = Files.readAllLines(csv.toPath());
        assertEquals(121, lines.size());
        assertEquals("Image,Channel,z,Frame,IntDen_Unfiltered", lines.get(0));
    }

    @Test public void preservesPositionAndSelectionAndUsesPixelArea() throws Exception {
        ImageStack stack = new ImageStack(2, 2);
        for (int value = 1; value <= 8; value++) {
            ByteProcessor p = new ByteProcessor(2, 2);
            p.setValue(value);
            p.fill();
            stack.addSlice(p);
        }
        ImagePlus image = new ImagePlus("sample,1", stack);
        image.setDimensions(2, 2, 2);
        image.getCalibration().pixelWidth = 2;
        image.getCalibration().pixelHeight = 3;
        image.setPosition(2, 1, 1);
        image.setRoi(0, 0, 1, 1);
        Flash.IntensityResult result = Flash.measureIntensity(image);
        assertEquals(8, result.rows.size());
        Flash.Measurement last = result.rows.get(7);
        assertEquals(2, last.frame);
        assertEquals(2, last.channel);
        assertEquals(2, last.z);
        assertEquals(192, last.integratedDensity, 0);
        assertEquals(2, image.getCurrentSlice());
        assertNotNull(image.getRoi());
        File csv = temp.newFile("result.csv");
        result.toCsv(csv);
        assertTrue(Files.readAllLines(csv.toPath()).get(1).startsWith("\"sample,1\","));
    }

    @Test(expected = java.io.IOException.class) public void rejectsEmptyFolder() throws Exception {
        Flash.runIntensityPipeline(temp.getRoot());
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsRgb() {
        Flash.measureIntensity(new ImagePlus("rgb", new ColorProcessor(2, 2)));
    }
}

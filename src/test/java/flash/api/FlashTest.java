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

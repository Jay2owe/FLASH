package flash.pipeline.intensity.spatial;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class SpatialResourceGuardsTest {

    /** Holds memory until less than the guard's reserve is free. */
    private static List<byte[]> fillPastReserve() {
        Runtime runtime = Runtime.getRuntime();
        long max = runtime.maxMemory();
        long reserve = Math.max(64L * 1024L * 1024L, max / 4L);
        System.gc();
        List<byte[]> held = new ArrayList<byte[]>();
        while (max - (runtime.totalMemory() - runtime.freeMemory()) > reserve) {
            held.add(new byte[4 * 1024 * 1024]);
        }
        return held;
    }

    @Test
    public void memoryThatIsNoLongerNeededDoesNotSkipAnImage() {
        List<byte[]> held = fillPastReserve();
        held.clear();
        SpatialResourceGuards.checkPairPlanePixels(32, 32);
        SpatialResourceGuards.checkMipPixels(1, 1);
    }

    @Test
    public void memoryStillInUseSkipsTheImage() {
        List<byte[]> held = fillPastReserve();
        try {
            SpatialResourceGuards.checkPairPlanePixels(1024, 1024);
            fail("Expected the guard to refuse");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage(), expected.getMessage().contains("heap reserve"));
        }
        assertTrue(held.size() > 0);
    }
}

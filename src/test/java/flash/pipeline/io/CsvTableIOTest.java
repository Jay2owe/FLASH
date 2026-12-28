package flash.pipeline.io;

import ij.measure.ResultsTable;
import flash.pipeline.results.ObjectCsvColumnOrder;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class CsvTableIOTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @After
    public void resetPublicationFaults() {
        CsvSupport.resetPublicationOperationsForTest();
    }

    @Test
    public void formatDist_usesDotDecimalUnderGermanLocale() {
        Locale original = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            assertEquals("1.500000", CsvTableIO.formatDist(1.5));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void formatDist_preservesInfSentinelUnderGermanLocale() {
        Locale original = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            assertEquals("Inf", CsvTableIO.formatDist(Double.NaN));
            assertEquals("Inf", CsvTableIO.formatDist(Double.POSITIVE_INFINITY));
            assertEquals("Inf", CsvTableIO.formatDist(Double.MAX_VALUE));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void writeAndLoadChannelCsv_roundTripsQuotedFieldsAndTrailingEmpty() throws Exception {
        List<String> header = new ArrayList<String>(Arrays.asList("Name", "Note", "Comment", "EmptyTail"));
        Map<String, Integer> colIdx = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < header.size(); i++) {
            colIdx.put(header.get(i), i);
        }

        List<List<String>> rows = new ArrayList<List<String>>();
        rows.add(new ArrayList<String>(Arrays.asList(
                "Animal, \"Alpha\"",
                "He said \"hello\"",
                "Line1\nLine2",
                "")));

        CsvTableIO.ChannelData channel = new CsvTableIO.ChannelData("C1", header, rows, colIdx);
        File csv = temp.newFile("channel.csv");
        CsvTableIO.writeChannelCsv(csv, channel);

        CsvTableIO.ChannelData loaded = CsvTableIO.loadChannelCsv(csv, "C1");
        assertNotNull(loaded);
        assertArrayEquals(header.toArray(new String[0]), loaded.header.toArray(new String[0]));
        assertEquals("Animal, \"Alpha\"", loaded.get(0, "Name"));
        assertEquals("He said \"hello\"", loaded.get(0, "Note"));
        assertEquals("Line1\nLine2", loaded.get(0, "Comment"));
        assertEquals("", loaded.get(0, "EmptyTail"));
    }

    @Test
    public void writeResultsTableCsv_roundsEveryValueWhenImagesAreSavedAtOnce() throws Exception {
        final int threads = 8;
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newFixedThreadPool(threads);
        try {
            for (int round = 0; round < 200; round++) {
                // Return ImageJ to the state it has before its first table is formatted.
                for (String name : new String[]{"df", "sf", "dfs"}) {
                    java.lang.reflect.Field field = ResultsTable.class.getDeclaredField(name);
                    field.setAccessible(true);
                    field.set(null, null);
                }
                final java.util.concurrent.CyclicBarrier start =
                        new java.util.concurrent.CyclicBarrier(threads);
                List<java.util.concurrent.Future<String>> texts =
                        new ArrayList<java.util.concurrent.Future<String>>();
                for (int t = 0; t < threads; t++) {
                    final File csv = new File(temp.getRoot(), "image" + t + ".csv");
                    texts.add(pool.submit(new java.util.concurrent.Callable<String>() {
                        @Override
                        public String call() throws Exception {
                            ResultsTable table = new ResultsTable();
                            table.incrementCounter();
                            table.addValue("Large", 1.23456789);
                            table.addValue("Small", 0.000123456789);
                            start.await();
                            CsvTableIO.writeResultsTableCsv(csv, table, Arrays.asList("Large", "Small"));
                            return Files.readAllLines(csv.toPath()).get(1);
                        }
                    }));
                }
                for (java.util.concurrent.Future<String> text : texts) {
                    assertEquals("round " + round, "1.235,1.235E-4,", text.get());
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void writeResultsTableCsv_honorsOrderedObjectColumns() throws Exception {
        ResultsTable table = new ResultsTable();
        table.incrementCounter();
        table.setValue("XM_um", 0, 10);
        table.setValue("Colocalisation with B", 0, 12);
        table.setValue("A_Costes_p_B", 0, 0.04);
        table.setValue("A_Pearson_B", 0, 0.7);
        table.setValue("A_Manders_M1_B", 0, 0.8);
        table.setValue("A_Manders_M2_B", 0, 0.6);
        table.setValue("A_Costes_Ta_B", 0, 21);
        table.setValue("A_Costes_Tb_B", 0, 18);
        table.setValue("A_Pearson_t_B", 0, 0.5);
        table.setValue("Label", 0, 7);
        table.setValue("Animal Name", 0, "Mouse1");
        table.setValue("Volume (micron^3)", 0, 101);
        table.setValue("Region", 0, "SCN");
        table.setValue("Atlas Key", 0, "allen_mouse_25um");
        table.setValue("Region ID", 0, "286");
        table.setValue("Region Acronym", 0, "SCH");
        table.setValue("Region Name", 0, "Suprachiasmatic nucleus");
        table.setValue("Hemisphere", 0, "RH");
        table.setValue("ROI", 0, "SCN1");
        table.setValue("XM", 0, 1);
        table.setValue("YM", 0, 2);
        table.setValue("ZM", 0, 3);
        table.setValue("Mean", 0, 4);

        List<String> ordered = ObjectCsvColumnOrder.orderedColumns("A",
                Arrays.asList(table.getHeadings()), Arrays.asList("A", "B"));

        File csv = temp.newFile("ordered-results.csv");
        CsvTableIO.writeResultsTableCsv(csv, table, ordered);

        CsvTableIO.ChannelData loaded = CsvTableIO.loadChannelCsv(csv, "A");
        assertNotNull(loaded);
        assertEquals(Arrays.asList(
                "Region",
                "Atlas Key",
                "Region ID",
                "Region Acronym",
                "Region Name",
                "Hemisphere",
                "ROI",
                "Animal Name",
                "Label",
                "Volume (micron^3)",
                "Mean",
                "XM",
                "YM",
                "ZM",
                "XM_um",
                "Colocalisation with B",
                "A_Pearson_B",
                "A_Manders_M1_B",
                "A_Manders_M2_B",
                "A_Costes_Ta_B",
                "A_Costes_Tb_B",
                "A_Pearson_t_B",
                "A_Costes_p_B",
                "run_id"
        ), loaded.header);
        assertEquals("Mouse1", loaded.get(0, "Animal Name"));
        assertEquals("7", loaded.get(0, "Label"));
        assertEquals("10", loaded.get(0, "XM_um"));
        assertEquals("12", loaded.get(0, "Colocalisation with B"));
        assertEquals(0.7, Double.parseDouble(loaded.get(0, "A_Pearson_B")), 0.0001);
        assertEquals(0.04, Double.parseDouble(loaded.get(0, "A_Costes_p_B")), 0.0001);
    }

    @Test
    public void objectIntensityColocColumnsUseCompactMetricNamesAndStableOrder() {
        List<String> ordered = ObjectCsvColumnOrder.orderedColumns("A", Arrays.asList(
                "A_CPCContains_B",
                "A_ROICostesP_B",
                "A_ObjMandersM2_B",
                "A_ObjPearsonT_B",
                "A_VolColoc30_B",
                "A_ObjCostesTa_B",
                "A_ObjPearson_B",
                "Colocalisation with B",
                "A_ROICostesTa_B",
                "A_ObjCostesP_B",
                "A_CPCColoc_B",
                "A_ObjMandersM1_B",
                "A_ObjCostesTb_B",
                "A_ROICostesTb_B"
        ), Arrays.asList("A", "B"));

        assertEquals(Arrays.asList(
                "Colocalisation with B",
                "A_ObjPearson_B",
                "A_ObjMandersM1_B",
                "A_ObjMandersM2_B",
                "A_ObjCostesTa_B",
                "A_ObjCostesTb_B",
                "A_ObjPearsonT_B",
                "A_ObjCostesP_B",
                "A_ROICostesTa_B",
                "A_ROICostesTb_B",
                "A_ROICostesP_B",
                "A_VolColoc30_B",
                "A_CPCColoc_B",
                "A_CPCContains_B"
        ), ordered);
    }

    @Test
    public void mergeResultsTableCsvAddsColumnsWithoutDroppingExistingOnes() throws Exception {
        File csv = temp.newFile("merge-results.csv");
        List<String> header = new ArrayList<String>(Arrays.asList("Region", "IntDen", "ManualNote"));
        Map<String, Integer> colIdx = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < header.size(); i++) {
            colIdx.put(header.get(i), i);
        }
        List<List<String>> rows = new ArrayList<List<String>>();
        rows.add(new ArrayList<String>(Arrays.asList("SCN", "10", "keep")));
        CsvTableIO.writeChannelCsv(csv, new CsvTableIO.ChannelData("DAPI", header, rows, colIdx));

        ResultsTable table = new ResultsTable();
        table.incrementCounter();
        table.setValue("Region", 0, "SCN");
        table.setValue("IntDen", 0, 12);
        table.setValue("Intensity_PatchinessCV50", 0, 0.25);

        assertTrue(CsvTableIO.mergeResultsTableCsv(csv, table,
                Arrays.asList("Region", "IntDen", "Intensity_PatchinessCV50")));

        CsvTableIO.ChannelData loaded = CsvTableIO.loadChannelCsv(csv, "DAPI");
        assertNotNull(loaded);
        assertEquals(Arrays.asList("Region", "IntDen", "ManualNote", "Intensity_PatchinessCV50", "run_id"),
                loaded.header);
        assertEquals("keep", loaded.get(0, "ManualNote"));
        assertEquals("12", loaded.get(0, "IntDen"));
        assertEquals(0.25, Double.parseDouble(loaded.get(0, "Intensity_PatchinessCV50")), 0.0001);
    }

    @Test
    public void mergeResultsTableCsvRefusesDifferentRowCount() throws Exception {
        File csv = temp.newFile("merge-row-count.csv");
        List<String> header = new ArrayList<String>(Arrays.asList("Region", "IntDen"));
        Map<String, Integer> colIdx = new LinkedHashMap<String, Integer>();
        colIdx.put("Region", Integer.valueOf(0));
        colIdx.put("IntDen", Integer.valueOf(1));
        List<List<String>> rows = new ArrayList<List<String>>();
        rows.add(new ArrayList<String>(Arrays.asList("SCN", "10")));
        CsvTableIO.writeChannelCsv(csv, new CsvTableIO.ChannelData("DAPI", header, rows, colIdx));

        ResultsTable table = new ResultsTable();
        table.incrementCounter();
        table.setValue("Region", 0, "SCN");
        table.incrementCounter();
        table.setValue("Region", 1, "SCN");

        assertFalse(CsvTableIO.mergeResultsTableCsv(csv, table, Arrays.asList("Region")));
    }

    @Test
    public void checkedAndOptionalWritesExposeFailureWithoutReplacingPriorGeneration()
            throws Exception {
        File csv = temp.newFile("write-fault.csv");
        byte[] sentinel = "Region,Value\nSCN,old\n".getBytes(CsvSupport.CHARSET);
        Files.write(csv.toPath(), sentinel);
        CsvTableIO.ChannelData channel = channelData("new");

        injectPublicationFault(CsvFault.WRITE);
        try {
            CsvTableIO.writeChannelCsvChecked(csv, channel, "run-required");
            throw new AssertionError("Required checked publication must throw");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("injected write failure"));
        }
        assertArrayEquals(sentinel, Files.readAllBytes(csv.toPath()));
        assertNoStagedCsv(csv);

        CsvTableIO.OptionalPublicationResult optional =
                CsvTableIO.writeChannelCsvOptional(csv, channel, "run-optional");
        assertFalse(optional.isPublished());
        assertEquals(csv.getAbsoluteFile(), optional.getTarget());
        assertNotNull(optional.getFailure());
        assertTrue(optional.getFailure().getMessage().contains("injected write failure"));
        assertArrayEquals(sentinel, Files.readAllBytes(csv.toPath()));
        assertNoStagedCsv(csv);
    }

    @Test
    public void mergeReopenFailureCannotReturnTrueOrReplacePriorGeneration() throws Exception {
        File csv = temp.newFile("merge-reopen-fault.csv");
        CsvTableIO.writeChannelCsv(csv, channelData("old"));
        byte[] prior = Files.readAllBytes(csv.toPath());

        ResultsTable replacement = resultsTable("new");
        injectPublicationFault(CsvFault.REOPEN);
        try {
            CsvTableIO.mergeResultsTableCsv(csv, replacement,
                    Arrays.asList("Region", "Value"), "run-merge");
            throw new AssertionError("Merge must not report success before reopen validation");
        } catch (CsvTableIO.PublicationException expected) {
            assertEquals(csv.getAbsoluteFile(), expected.getTarget());
            assertTrue(expected.getCause().getMessage()
                    .contains("injected reopen validation failure"));
        }

        assertArrayEquals(prior, Files.readAllBytes(csv.toPath()));
        assertNoStagedCsv(csv);
    }

    @Test
    public void appendMoveFailureCannotReturnTrueOrReplacePriorGeneration() throws Exception {
        File csv = temp.newFile("append-move-fault.csv");
        CsvTableIO.writeChannelCsv(csv, channelData("old"));
        byte[] prior = Files.readAllBytes(csv.toPath());

        ResultsTable appended = resultsTable("new");
        injectPublicationFault(CsvFault.MOVE);
        try {
            CsvTableIO.appendResultsTableCsv(csv, csv, "DAPI", appended,
                    Arrays.asList("Region", "Value"), "run-append");
            throw new AssertionError("Append must not report success before replacement");
        } catch (CsvTableIO.PublicationException expected) {
            assertEquals(csv.getAbsoluteFile(), expected.getTarget());
            assertTrue(expected.getCause().getMessage().contains("injected move failure"));
        }

        assertArrayEquals(prior, Files.readAllBytes(csv.toPath()));
        assertNoStagedCsv(csv);
    }

    private static CsvTableIO.ChannelData channelData(String value) {
        List<String> header = new ArrayList<String>(Arrays.asList("Region", "Value"));
        Map<String, Integer> columns = new LinkedHashMap<String, Integer>();
        columns.put("Region", Integer.valueOf(0));
        columns.put("Value", Integer.valueOf(1));
        List<List<String>> rows = new ArrayList<List<String>>();
        rows.add(new ArrayList<String>(Arrays.asList("SCN", value)));
        return new CsvTableIO.ChannelData("DAPI", header, rows, columns);
    }

    private static ResultsTable resultsTable(String value) {
        ResultsTable table = new ResultsTable();
        table.incrementCounter();
        table.setValue("Region", 0, "SCN");
        table.setValue("Value", 0, value);
        return table;
    }

    private static void injectPublicationFault(final CsvFault fault) {
        final CsvSupport.PublicationOperations defaults =
                CsvSupport.defaultPublicationOperations();
        CsvSupport.setPublicationOperationsForTest(new CsvSupport.PublicationOperations() {
            @Override
            public PrintWriter openWriter(File staged) throws IOException {
                if (fault == CsvFault.WRITE) {
                    throw new IOException("injected write failure for " + staged.getAbsolutePath());
                }
                return defaults.openWriter(staged);
            }

            @Override
            public void validate(File staged) throws IOException {
                if (fault == CsvFault.REOPEN) {
                    throw new IOException("injected reopen validation failure for "
                            + staged.getAbsolutePath());
                }
                defaults.validate(staged);
            }

            @Override
            public void replace(Path staged, Path target) throws IOException {
                if (fault == CsvFault.MOVE) {
                    throw new IOException("injected move failure for " + target);
                }
                defaults.replace(staged, target);
            }
        });
    }

    private static void assertNoStagedCsv(File csv) {
        File[] leftovers = csv.getAbsoluteFile().getParentFile().listFiles((dir, name) ->
                name.startsWith("." + csv.getName() + ".") && name.endsWith(".tmp"));
        assertTrue(leftovers == null || leftovers.length == 0);
    }

    private enum CsvFault {
        WRITE,
        REOPEN,
        MOVE
    }
}

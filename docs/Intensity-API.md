# Measure intensity without a project

**Preview build only.** These calls require the FLASH build containing `flash.api.Flash`. The Fiji update-site version 5.3.0 supports the [project macro](FIJI.md#automation).

Use this for unfiltered measurements across entire grayscale planes. For region selections, masks, preprocessing, named channels and condition summaries, use the [Fiji project workflow](FIJI.md#run-in-fiji).

For individual objects, see [Count 3D objects and measure a second channel](Objects-API.md).

## Quick example

In Fiji open **File > New > Script**, choose **Language > Groovy** and paste the following. Run it and choose the extracted [demo/data folder](../demo/data). The output goes to the script console. No plot or project is created.

```groovy
import flash.api.Flash
import ij.IJ

def folder = IJ.getDirectory("Choose demo/data")
if (!folder) return
def result = Flash.runIntensityPipeline(new File(folder))
println result.rows.size()
def signal = result.rows.find {
    it.image == "Simulated-A01_LH_Demo.tif" &&
    it.channel == 2 && it.z == 1 && it.frame == 1
}
println signal.integratedDensity
```

Expect 120 rows and a value of 94937. The example selects a row by identity so it still works if the display order changes.

## Arguments

| Call | Required input | What it measures |
|---|---|---|
| `Flash.measureIntensity(image)` | One ImageJ `ImagePlus` | Every channel, slice and frame of the supplied image. An active selection is ignored. |
| `Flash.runIntensityPipeline(folder)` | A Java `File` representing a directory | Every .tif or .tiff file directly inside it, sorted by filename. Subfolders are skipped. |

Both use unfiltered whole planes. There are no threshold presets or implicit processing steps. Use grayscale channels. Split a packed RGB colour image into channels first. The folder call stops on missing inputs or an unreadable TIFF.

## Result object

Both calls return a `Flash.IntensityResult`. Its `rows` list is read-only. Each `Flash.Measurement` has the five fields below. The row order within each image is frame, depth and then channel, with channel changing fastest.

| Access | Table column | Meaning |
|---|---|---|
| `row.image` | Image | Window title for an open image or filename including extension for a folder. |
| `row.channel` | Channel | Channel number from 1. In the demo, 1 is DAPI and 2 is Signal. |
| `row.z` | z | Depth slice from 1. |
| `row.frame` | Frame | Time point from 1. A static stack has frame 1. |
| `row.integratedDensity` | IntDen_Unfiltered | Mean intensity multiplied by calibrated area, in intensity units times squared spatial units. With uncalibrated pixels the area is a pixel count. |

## Accessing results

Append this to the first script. List positions start at zero. Each call to `toTable()` creates an independent ImageJ ResultsTable. `toCsv(file)` writes all rows directly and replaces an existing file at that path.

```groovy
println result.rows[0].image
def table = result.toTable()
println table.getValue("IntDen_Unfiltered", 0)
def destination = IJ.getDirectory("Choose output folder")
if (destination) result.toCsv(new File(destination, "intensity.csv"))
```

## Worked examples

To measure the active image instead, open one practice TIFF and run this separate Groovy script. The table has ten rows for the two channels and five slices. Showing the table is optional.

```groovy
import flash.api.Flash
import ij.IJ

def result = Flash.measureIntensity(IJ.getImage())
result.toTable().show("Whole-image intensity")
```

In Java, use the same methods with explicit types. This example accepts input and output paths supplied by a caller.

```java
import flash.api.Flash;
import java.io.File;
import java.io.IOException;

class MeasureFolder {
    static void export(File input, File output) throws IOException {
        Flash.IntensityResult result = Flash.runIntensityPipeline(input);
        for (Flash.Measurement row : result.rows) {
            System.out.println(row.image + " " + row.integratedDensity);
        }
        result.toCsv(output);
    }
}
```

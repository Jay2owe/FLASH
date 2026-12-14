# Count 3D objects and measure a second channel

**FLASH 5.4.0 or later** · Requires a FLASH build with `flash.api.Flash` and the native mcib3d counter. For the installed plugin, see [Run in Fiji](FIJI.md#count-objects-in-fiji).

Detect nuclei in one channel, then measure the signal inside those same objects in a second channel. You can reuse the label image without segmenting again.

## Quick example

Download [the artificial A01 stack](../demo/data/Simulated-A01_LH_Demo.tif). In Fiji choose **File > New > Script**, select **Groovy**, paste this example and choose **Run**. Select A01 in the file chooser.

```groovy
import flash.api.Flash
import ij.IJ

def path = IJ.getFilePath("Choose the A01 TIFF")
if (!path) return
def image = IJ.openImage(path)
def nuclei = Flash.selectStack(image, 1, 1)
def signal = Flash.selectStack(image, 2, 1)
def objects = Flash.countObjects(nuclei, 100)
def measured = Flash.measureObjects(objects.labels, signal)
println measured.count
```

Expect **9**. The first call to the counter measures nuclear stain. The last call measures the second channel inside the same shapes. Neither opens a results window.

## Arguments

| Call | Inputs and defaults |
|---|---|
| `Flash.selectStack(image, channel, frame)` | Copy every depth slice for a single channel and time point. Both start at 1. Spatial calibration is copied. |
| `Flash.countObjects(stack, threshold)` | One grayscale stack and an integer cutoff. Connected nonzero voxels at or above the threshold form objects. Default size range is 1 through 2,147,483,647 voxels. Keep edges and measure the input stack. |
| `Flash.countObjects(stack, threshold, minVoxels, maxVoxels, excludeXYEdges, redirect)` | Set the inclusive size limits, remove objects touching the sides with `true`, and measure a matching grayscale stack or pass `null` for the source. Touching only the top or bottom depth slice does not exclude an object. |
| `Flash.measureObjects(labels, redirect)` | Give each object a unique positive integer label with zero background. Supply an aligned image with matching dimensions or use `null` for geometry alone. Without intensity data, Mean and IntDen are missing (`NaN`). |

The counter uses the native connected-component method. Model-based segmentation and project filters are separate options in Fiji.

## Result object

Both analysis calls return `Flash.ObjectResult`. Its contents are accessible directly.

| Access | What you get |
|---|---|
| `measured.count` | Number of retained objects. |
| `measured.labels` | ImageJ image stack of object identifiers. Zero marks background. Changing it does not recalculate measurements. |
| `measured.toTable()` | A separate ImageJ ResultsTable with one row per object. Rows start at 0. |
| `measured.toCsv(file)` | Writes the complete numeric table and replaces an existing file at that path. An empty run writes the Label header only. |

### Table columns

| Column | What it measures |
|---|---|
| Label | Integer value in the label stack. Match across channels by this value. |
| Volume, Surface | Object volume and exposed surface. The heading gives the units, cubic and square micrometres with physical calibration or pixel units otherwise. |
| Mean, IntDen | Average and sum of the measured voxel intensities. This object sum has no pixel-area multiplier. |
| XM, YM, ZM | Intensity-weighted centre where available, otherwise geometric centre, in zero-based image coordinates. |
| BX, BY, BZ | Minimum coordinates of the enclosing rectangular box, starting at zero. |
| B-width, B-height, B-depth | Box extents in pixels and slices. |
| B-volume (voxels), B-volume (micron^3) | Volume of the enclosing box including background. Physical box volume is unavailable without physical calibration. |

## Accessing results

Append this to the quick example. The table can be sorted differently from the label image, so look up label 5 explicitly.

```groovy
def table = measured.toTable()
def row = (0..<table.size()).find { table.getValue("Label", it) == 5 }
if (row != null) {
    println table.getValue("Mean", row)
    println table.getValue("IntDen", row)
}
def output = IJ.getDirectory("Choose output folder")
if (output) measured.toCsv(new File(output, "objects.csv"))
```

## Worked example

On slice 3 of the A01 label stack, these are the identifiers at the centres of the nine objects.

| Image coordinate | x = 16 | x = 32 | x = 48 |
|---|---:|---:|---:|
| y = 16 | 1 | 2 | 3 |
| y = 32 | 4 | **5** | 6 |
| y = 48 | 7 | 8 | 9 |

For **label 5**, the Signal intensity sum is **41,552** across 125 voxels. Dividing gives a mean of **332.416**. Each voxel occupies 1 × 1 × 2 cubic micrometres, so the object occupies **250 cubic micrometres**. Its enclosing box measures 9 × 9 × 5 voxels and includes background.

To see the corresponding label stack and table, append these optional display lines.

```groovy
measured.labels.setSlice(3)
measured.labels.setDisplayRange(0, measured.count)
measured.labels.show()
measured.toTable().show("Signal by object")
```

Try threshold 600 on the nuclear channel. The stack contains no values that high and the count falls to zero.

[Java example for running without Fiji windows](../demo/PracticeObjects.java) · [Measure whole planes instead](Intensity-API.md)

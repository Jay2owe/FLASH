# Run a FLASH project from code

In FLASH 5.4.0 or later, use `Flash.runPipeline` to automate the same stages that FLASH runs from a macro. Use [whole-image intensity](Intensity-API.md) or [3D object measurements](Objects-API.md) if you want values directly in memory. [Fiji instructions](FIJI.md) cover setup without scripting.

## Quick example

In Fiji choose **File > New > Script**, select **Groovy** and run the following. Choose an existing project root containing the FLASH folder. You can make one with the [practice macro](../demo/README.md#run-in-fiji). Use a copy to protect previous work.

```groovy
import flash.api.Flash
import flash.api.Flash.Step
import ij.IJ

def root = IJ.getDirectory("Choose a configured project")
if (!root) return
def result = Flash.runPipeline(new File(root), Step.INTENSITY, Step.AGGREGATE)
println result.failedStages
println result.tables
```

## Arguments

`Flash.runPipeline(project, steps...)` takes an existing folder and one or more stages. To supply macro settings, use `Flash.runPipeline(project, settings, steps...)`. Each stage runs at most once, in the numbered order below. Select aggregation explicitly. The Java entry point requests headless execution and defaults to skipping existing output. A stage that requires interactive setup still needs the corresponding saved inputs.

| Order | Java stage | ImageJ macro flag | What to prepare and what to inspect |
|---:|---|---|---|
| 0 | CONFIGURE | run_bin | Supply channel configuration or a saved setup preset. Inspect the channel names and filters under FLASH/Config. |
| 1 | REGIONS | run_roi | Define regions of interest and orientation in Fiji first if drawing is required. Inspect the saved selections against the source images. |
| 2 | DECONVOLVE | run_deconv | Supply a restoration preset and microscope settings. Compare the restored image with the raw stack. |
| 3 | PRESENTATION | run_split | Use the configured channels and display ranges to export presentation images. |
| 4 | OBJECTS | run_3d | Select a segmentation engine and size limits in setup. Match each object label to its table row. |
| 5 | SPATIAL | run_spatial | Prepare matching object channels. Review the selected distances, pairs and maps with their calibration. |
| 6 | LINE_DISTANCE | run_distance | Supply the line and image inputs for distance measurements. Check the reference line before comparing distances. |
| 7 | INTENSITY | run_intensity | Select the measured channels, depth and regions. Open the per-channel tables. |
| 8 | AGGREGATE | run_aggregate | Combine measurement tables using project conditions and subjects. Check the grouping before statistics. |
| 9 | STATISTICS | run_statistics | Supply the comparison settings. Check the experimental unit and groups in the statistical outputs. |
| 10 | EXCEL | run_excel | Export available summaries to a workbook and check the sheet labels. |
| 11 | SPECTRAL | run_spectral_decontamination | Experimental spectral correction. Inspect corrected channels before using them as inputs to a separate measurement run. |
| 12 | FIGURE | run_repfig | Use the representative-image settings to export a figure. Check selected images and channel ranges. |

Changing argument order does not reorder execution. If you need a later stage to produce inputs for an earlier one, make two calls and check the first result before starting the second.

| Setting | Effect |
|---|---|
| `parallel=false threads=1` | Process serially with one analysis worker. |
| `overwrite=skip` | Keep existing output. Use a new folder for a fresh run. |
| `overwrite=auto` | Allow existing results to be replaced. |
| `no_qc` | Suppress the optional quality report. |
| `z_slice_mode=full` | Use the complete depth range. |
| `intensity.preset=roi_mean` | Measure across the full region, including background. |

## Result object

`Flash.PipelineResult` describes the project run. It contains locations and status. Individual measurements stay in the project tables.

| Access | Meaning |
|---|---|
| `result.success` | True when the runner reported no failed or cancelled stages. An existing file may have been skipped. |
| `result.failedStages` | Read-only list of failed stage names or a reason the run could not start. |
| `result.project` | Absolute project folder. |
| `result.results` | FLASH/Results, including the run summary where available. |
| `result.tables` | Tables under the results folder. |
| `result.images` | Analysis Images under the results folder. |
| `result.records` | Run Records under the results folder. |

These paths are Java File objects. A location can be absent when its producer was skipped. Invalid arguments raise an exception before processing. Examine the ImageJ log for stage-specific details.

## Accessing results

Append this to the first script to read the Signal measurements in the practice project.

```groovy
if (!result.success) throw new IllegalStateException(result.failedStages.toString())
def file = new File(result.tables, "Intensity/Signal.csv")
if (!file.isFile()) throw new FileNotFoundException(file.path)
def table = ij.measure.ResultsTable.open(file.path)
println table.size()
println table.getValue("IntDen_Unfiltered", 0)
```

## Worked example

For the twelve practice images, run the [supplied macro](../demo/run_demo.ijm) first to create an isolated project. To repeat only the intensity stage, choose that practice folder in the following standalone script. This deliberately overwrites the practice measurements.

```groovy
import flash.api.Flash
import ij.IJ

def folder = IJ.getDirectory("Choose the practice output folder")
if (!folder) return
def settings = "parallel=false threads=1 overwrite=auto no_qc " +
    "z_slice_mode=full intensity.preset=roi_mean intensity.spatial=false intensityV2.useDeconv=false"
def result = Flash.runPipeline(new File(folder), settings, Flash.Step.INTENSITY)
println result.success
println result.tables
```

Expect 60 rows per channel. [Find subject A01 and check the signal](FIJI.md#worked-example) by its subject identifier and slice. A CSV can be sorted in a different order.

## ImageJ macro

In **Plugins > New > Macro**, run this on a configured project. The original macro route can automatically aggregate successful measurements. Supply `no_aggregate` to request intensity alone.

```java
project = getDirectory("Choose project");
run("FLASH", "dir=[" + project + "] run_intensity no_aggregate overwrite=skip");
```

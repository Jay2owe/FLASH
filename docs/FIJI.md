# FLASH

Measure fluorescence across images, count objects in three dimensions or compare their locations. Start with the twelve practice images to see how a measurement gets from a channel in Fiji to a row in a spreadsheet.

[Run in Fiji](#run-in-fiji) | [Illustrated workflows](Workflows.md) · [Read and save results](#read-and-save-results) · [Worked example](#worked-example) · [Automation](#automation) · [Command reference](#command-reference)

## Install

1. In Fiji choose **Help > Update...** and open **Manage update sites**.
2. Enable **FLASH**. If it is missing, choose **Add Unlisted Site**, name it **FLASH** and enter `https://sites.imagej.net/FLASH/`.
3. Apply changes and restart Fiji. Look for **Plugins > FLASH**.

## Prepare your data

[Download the repository ZIP](https://github.com/Jay2owe/FLASH/archive/refs/heads/master.zip) and extract it. Open [demo/data](../demo/data) to locate the twelve simulated TIFF stacks. Select only the TIFFs for analysis. Leave `pixel_truth.csv` aside for checking the answers. Put the project output in a separate empty folder.

Each file represents one subject, with five depth slices and two channels. Channel 1 is a simulated nuclear stain (DAPI) and channel 2 is Signal. Each pixel covers one square micrometre. The slices are two micrometres apart. Confirm those values in **Image > Properties** if you are checking an individual stack.

## Run in Fiji

1. Open **Plugins > FLASH**. Choose **+ New project**, give it a name and choose an empty **Output root**. Add the twelve TIFFs and choose **Save & Open**.
2. Choose **Clear Recipe**. Select **Set Up Configuration** and **Fluorescence Intensity Analysis**. Leave the presentation and object analysis modules off. Choose **Check my data**, then **Run**.
3. In setup, name the channels **DAPI** and **Signal** in that order. Use all five slices. For the raw measurements, leave deconvolution off and keep the input pixels unchanged.
4. With no saved regions, choose **Analyse Full Images**. Use **ROI mean - all channels**. A region of interest (ROI) here covers the entire plane. Complete the intensity run.
5. Open the output folder and find the Signal table below. Check the unfiltered column first. The practice macro also fixes the filter steps so the filtered and unfiltered measurements agree.

![Intensity measurement modes](../src/main/resources/help/analysis/intensity/modes.jpg)

### Count objects in Fiji

1. Open the same practice project. Clear the selection and choose **Quick cell count**. Confirm **3D Object Analysis** is selected.
2. Choose the DAPI channel for detection. For a simple threshold comparison, use the native counter with raw pixels, threshold 100, a minimum of one voxel and no restrictive upper size limit. Keep edge objects.
3. Preview the middle slice of A01. Look for three rows of three separate objects. Save the label image and object measurements with the run.
4. To measure the other marker, redirect intensity measurement to Signal. Match the label value in the image with the label in the object table. The five slices describe the same nine objects.

![Segmentation and counting controls](../src/main/resources/help/analysis/three-d-object/segment-count.jpg)

*The illustration counts five objects inside a selected region. The A01 practice run counts all nine objects in the stack.*

## Settings

| Question | Choose | What changes |
|---|---|---|
| How strong is the signal across each whole region? | ROI mean - all channels | Every measured channel uses the whole region. |
| How much of the region is positive? | Area fraction (% positive) | Thresholds define the positive pixels. Check the mask before comparing conditions. |
| Where are bright spots? | Threshold puncta only | Applies thresholds to punctate channels and keeps cellular channels as whole-region measurements. |
| How much signal is inside a neuronal mask? | NeuN-restricted signal | Restricts other channels to pixels positive for the NeuN marker. |
| How do I use only left-side regions? | Hemisphere-LH-only ROI measurement | Selects region sets with LH in their name. |

For a different question, start with **Quick cell count** for objects or **Standard 3D + Intensity** for both. Check which modules the recipe selected. **Presentation** and **Make Representative Image Figure** are separate from measuring intensity.

## Read and save results

Open the project output folder. The tables are already saved as comma-separated values (CSV). Open them in a spreadsheet and import the subject column as text.

| Location under `FLASH/Results/` | How to use it |
|---|---|
| `Tables/Intensity/DAPI.csv` | Look up the nuclear stain measurement. |
| `Tables/Intensity/Signal.csv` | Look up the second channel for the same subject and slice. |
| `Run Records/` | Check settings for a run. Open **Plugins > FLASH Runs...** to browse the history. |
| `Tables/Project Summary/` | Find combined tables after running **Combine results per condition / animal**. |

For this practice run, each channel has 60 rows. The five slices from each subject are repeated measurements. There are twelve subjects in total.

| Column | Meaning |
|---|---|
| `Animal Name` | Subject identifier, including the `Simulated-` prefix. |
| `z` | Slice number starting at 1. Match this and the subject across channels. |
| `IntDen_Unfiltered` | Mean unfiltered intensity times the measured area. This uses the original pixels. |
| `IntDen` | Integrated intensity after the chosen filtering, across the region. |
| `%Area` | Area fraction reported for the filtered region. Check the threshold settings when interpreting it. |
| `IntDen_binarized` | Raw signal inside the threshold mask, when enabled. |
| `%Area_binarized` | Area fraction reported for the binary measurement, when enabled. |

## Worked example

Open `Signal.csv`, filter **Animal Name** to **Simulated-A01** and **z** to **1**. Compare with [the supplied answers](../demo/data/pixel_truth.csv) using **A01**, **Signal**, **1**.

| Channel | Slice | Expected unfiltered integrated intensity |
|---|---:|---:|
| DAPI | 1 | 96,946 |
| Signal | 1 | 94,937 |

The Signal plane has 64 × 64 pixels. Divide 94,937 by 4,096 to get a mean of about 23.18 intensity units. On these images each pixel covers one square micrometre, so the pixel sum equals integrated intensity numerically. On your own images divide by the calibrated area. Slice spacing does not enter a single-plane area calculation.

## Automation

- [Run a project pipeline](Pipeline.md) with explicit steps for preparation, analysis and export.

- [Count objects and measure another channel](Objects-API.md) using FLASH 5.4.0 or later. The example shows how to extract one object and save the full table.

- [Run the supplied Fiji macro](../demo/README.md#run-in-fiji) to create a complete demo project with copied inputs and two channel tables. Select an empty destination. The [macro source](../demo/run_demo.ijm) sets every option used in the example.
- [Measure TIFFs from Java or the Fiji Script Editor](Intensity-API.md) to get numerical rows directly without a project or figures. Check the version note first.

For an existing configured project, open **Plugins > New > Macro**, paste this code and choose **Run**. Select the project root containing the FLASH folder. This example uses the project's saved settings.

```java
project = getDirectory("Choose a configured FLASH project");
run("FLASH", "dir=[" + project + "] run_intensity parallel=false threads=1 no_aggregate");
```

## Troubleshooting

- **Only one slice per subject** — Check the slice selection and whether a projection was used.
- **The value differs from the example** — Check channel order, pixel area and slice number. Compare `IntDen_Unfiltered` first. A filter can change `IntDen`.
- **No subject column in the output** — The direct Java table identifies the source by filename. Use the project workflow for subject and condition metadata.

## Command reference

| Fiji command | Task |
|---|---|
| Plugins > FLASH | Create or open a project and run analyses. |
| Plugins > FLASH Runs... | Inspect previous runs. |
| Help > About FLASH | Check the installed version. |
| Help > Send FLASH Feedback... | Open the feedback form. |

[Full module guide on ImageJ.net](https://imagej.net/plugins/flash) · [Practice dataset](../demo/README.md)

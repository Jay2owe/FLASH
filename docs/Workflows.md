# FLASH workflows in Fiji

Open **Plugins > FLASH**, choose the project, then clear the current recipe to select individual tasks. Review the chosen settings and choose **Run**. The illustrations below come from the FLASH help windows. For the synthetic measurements, use the [practice guide](FIJI.md).

- [Set up channels and check the preview](#set-up-channels-and-check-the-preview)
- [Build a filter and compare settings](#build-a-filter-and-compare-settings)
- [Draw regions and orient images](#draw-regions-and-orient-images)
- [Restore a blurred stack](#restore-a-blurred-stack)
- [Separate overlapping fluorescence](#separate-overlapping-fluorescence)
- [Export single channels and merges](#export-single-channels-and-merges)
- [Build a representative figure](#build-a-representative-figure)
- [Measure fluorescence](#measure-fluorescence)
- [Count objects and measure another marker](#count-objects-and-measure-another-marker)
- [Compare spatial relationships](#compare-spatial-relationships)
- [Combine measurements by subject](#combine-measurements-by-subject)
- [Compare conditions](#compare-conditions)
- [Export a spreadsheet](#export-a-spreadsheet)

## Set up channels and check the preview

Select **Set Up Configuration**. Choose representative images, name each channel and confirm its position. Select the full depth range or a defined subset. Preview dim and bright examples before saving the configuration.

Reopen the project and check the saved channel order. The project stores it in `FLASH/Config/.settings/channel_config.json`. For the practice stacks, channel 1 is DAPI and channel 2 is Signal.

![Set Up Configuration help, overview](../src/main/resources/help/analysis/set-up-configuration/overview.jpg)

![Set Up Configuration help, check settings](../src/main/resources/help/analysis/set-up-configuration/check-settings.jpg)

## Build a filter and compare settings

Select **Set Up Configuration**. Choose one channel and inspect its input before adding a filter. Rerun the preview after each change. Compare parameter variants on the same image before selecting one.

Keep the input visible during comparison. A display range changes how pixels look. A processing filter can change the numbers used for detection or measurement.

![Set Up Configuration help, macro building](../src/main/resources/help/analysis/set-up-configuration/macro-building.jpg)

![Set Up Configuration help, parameter variations](../src/main/resources/help/analysis/set-up-configuration/parameter-variations.jpg)

## Draw regions and orient images

Select **Draw ROIs and Orientate Images**. Open the reference image, orient it, draw the region of interest and name the region set consistently across subjects. Save the selections before continuing.

Reopen the saved regions and inspect their boundaries on each measured channel. A rotation or flip changes the coordinate system. Check left and right before comparing hemispheres.

![Draw ROIs and Orientate Images help, orientate rois](../src/main/resources/help/analysis/draw-save-rois/orientate-rois.jpg)

## Restore a blurred stack

Select **3D Deconvolution**. Check pixel spacing, depth spacing and microscope settings. Choose the restoration engine and a point spread function appropriate to the acquisition. Compare the preview at the same display range.

Inspect edges across several slices for halos or new bright spots. Record which analyses use the restored stack. The supplied raw intensity answers apply to unchanged pixels.

![3D Deconvolution help, deconvolution](../src/main/resources/help/analysis/deconvolution/deconvolution.jpg)

## Separate overlapping fluorescence

Select **Spectral Decontamination (Experimental)**. Select the relevant channels and configure the reference signal. Use controls to check how much signal crosses into the other channel. Inspect the corrected preview.

Compare each corrected channel with its original. Check whether signal is lost in areas where both markers are expected. Keep this experimental correction separate from the raw reference run.

![Spectral Decontamination (Experimental) help, spectral decontamination](../src/main/resources/help/analysis/spectral-decontamination/spectral-decontamination.jpg)

## Export single channels and merges

Select **Make Presentation Images**. Select channels, colours, display limits and the required combinations. Use the same limits across samples intended for comparison.

Check each channel against the merged image. Keep the raw data for measurements. The exported colours and contrast are display choices.

![Make Presentation Images help, presentation images](../src/main/resources/help/analysis/split-merge/presentation-images.jpg)

## Build a representative figure

Select **Make Representative Image Figure**. Review image selection, channel order, locked ranges and layout before exporting. Keep selection evidence and source identifiers with the figure.

Inspect the exported figure against the source images and confirm the calibration used for scale bars. A representative field illustrates the data. Use the full sample table for comparisons.

![Make Representative Image Figure help, representative figure](../src/main/resources/help/analysis/representative-figure/representative-figure.jpg)

## Measure fluorescence

Select **Fluorescence Intensity Analysis**. Select a whole region, thresholded positive pixels or a mask from another channel. Review the mask on the image before choosing a spatial breakdown.

Open `FLASH/Results/Tables/Intensity/` and select the channel. Match subject and depth before comparing values. [Check the two expected A01 measurements](FIJI.md#worked-example).

![Fluorescence Intensity Analysis help, modes](../src/main/resources/help/analysis/intensity/modes.jpg)

![Fluorescence Intensity Analysis help, spatial](../src/main/resources/help/analysis/intensity/spatial.jpg)

## Count objects and measure another marker

Select **3D Object Analysis**. Select a segmentation engine, channel and size limits. Preview the labels on adjacent slices. For a second marker, use the same object shapes and redirect the intensity measurement.

Match Label values to the label image. [The A01 example](Objects-API.md#worked-example) shows the nine object positions and the Signal measurement for label 5.

![3D Object Analysis help, segment count](../src/main/resources/help/analysis/three-d-object/segment-count.jpg)

*The illustration counts five objects inside a selected region. The A01 practice run counts all nine objects in the stack.*

![3D Object Analysis help, colocalisation](../src/main/resources/help/analysis/three-d-object/colocalisation.jpg)

![3D Object Analysis help, morphometry](../src/main/resources/help/analysis/three-d-object/morphometry.jpg)

## Compare spatial relationships

Select **Spatial Analysis**. Choose the source and partner channels. Select the required spatial measurements and check voxel calibration. For directional comparisons, record which channel supplies the objects being counted.

Read pairwise results with source and partner identifiers. Compare both directions when their denominators differ. In the object tables, `Morph_` identifies morphology and `MorphTexture_` identifies texture measurements. Inspect maps in `FLASH/Results/Analysis Images/`.

![Spatial Analysis help, colocalisation](../src/main/resources/help/analysis/spatial/colocalisation.jpg)

![Spatial Analysis help, morphometry](../src/main/resources/help/analysis/spatial/morphometry.jpg)

## Combine measurements by subject

Select **Combine results per condition / animal**. Review subject and condition names before combining the per-image results. Check the number of images contributing to each subject.

Open `FLASH/Results/Tables/Project Summary/`. Look for `3D Objects.csv`, `Image Intensities.csv` and `Conditions.csv` as applicable. Keep projected and volumetric results separate. In the practice dataset there are six subjects per group.

![Combine results per condition / animal help, aggregation](../src/main/resources/help/analysis/aggregation/aggregation.jpg)

## Compare conditions

Select **Statistical Analysis**. Choose the metric and comparison groups. Check the number of independent subjects in each group before running. Preserve any pairing specified by the study design.

Read `Statistics.csv` alongside the group summaries. Record the comparison, sample size, test and any correction used. The simulated Signal difference is built into the practice images.

![Statistical Analysis help, statistics](../src/main/resources/help/analysis/statistics/statistics.jpg)

## Export a spreadsheet

Select **Excel Summary Export**. Run the required analyses and aggregation first. Close any previous copy of the workbook before exporting.

Open `FLASH/Results/Summary.xlsx`. Compare the subject names and one measurement with the project summary tables before sharing the workbook.

![Excel Summary Export help, excel export](../src/main/resources/help/analysis/excel-export/excel-export.jpg)

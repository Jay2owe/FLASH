import flash.api.Flash;
import ij.ImagePlus;
import ij.io.Opener;
import java.io.File;
import java.nio.file.Files;

public class PracticeObjects {
    public static void main(String[] args) throws Exception {
        ImagePlus image = new Opener().openImage(args[0]);
        ImagePlus nuclei = Flash.selectStack(image, 1, 1);
        ImagePlus signal = Flash.selectStack(image, 2, 1);
        Flash.ObjectResult counted = Flash.countObjects(nuclei, 100);
        Flash.ObjectResult measured = Flash.measureObjects(counted.labels, signal);
        measured.toCsv(new File(args[1]));
        for (int y = 16; y <= 48; y += 16) {
            for (int x = 16; x <= 48; x += 16) {
                System.out.print((int) counted.labels.getStack().getProcessor(3).getf(x,y) + " ");
            }
            System.out.println();
        }
        for (String line : Files.readAllLines(new File(args[1]).toPath())) System.out.println(line);
    }
}

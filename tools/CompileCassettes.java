import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.nio.file.Files;

// Optional asset compiler. Run from the repository root with JDK 17+ and ImageMagick:
// java tools/CompileCassettes.java <LOONA.png> <TXT.png> <StrayKids.png> <Classic.png>
class CompileCassettes {
    record Tape(int left, int top, int width, int height, int tab, int radius, int lip) {
        // Mirror the shell outline around the vertical centre line.
        int pixel(int x, int y, int p) {
            int side = Math.min(x, width - 1 - x);
            int bottom = side < width / 6 ? height - lip : height;
            int dx = Math.max(0, tab + radius - side);
            int dy = Math.max(0, radius - Math.min(y, bottom - 1 - y));
            boolean inTab = y >= height * .635 + tab - side && y <= height * .925 - tab + side;
            if (side < tab ? !inTab : y >= bottom || dx*dx + dy*dy > radius*radius) return 0;
            int neighbour = Math.max((p >> 16) & 255, p & 255);
            int spill = ((p >> 8) & 255) - neighbour;
            if (spill <= 18) return p;
            int alpha = Math.max(0, 255 - (spill - 18) * 3);
            return alpha == 0 ? 0 : (alpha << 24) | (p & 0xff00ff) | (neighbour << 8);
        }

        void compile(File input, File output) throws Exception {
            var source = ImageIO.read(input);
            if (source.getWidth() != 1728 || source.getHeight() != 2304)
                throw new IllegalArgumentException("Expected a 1728 x 2304 template");
            var shell = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < height; ++y)
                for (int x = 0; x < width; ++x)
                    shell.setRGB(x, y, pixel(x, y, source.getRGB(left+x, top+y)));
            var temp = Files.createTempFile("shell", ".png");
            try {
                ImageIO.write(shell, "png", temp.toFile());
                var job = new ProcessBuilder("convert", temp.toString(), "-strip", "-define",
                    "webp:lossless=true", output.toString()).inheritIO().start();
                if (job.waitFor() != 0) throw new IllegalStateException("WebP encoding failed");
            } finally {
                Files.deleteIfExists(temp);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Tape[] tapes = {
            new Tape(117, 565, 1493, 918, 32, 53, 7),
            new Tape(72, 529, 1583, 979, 28, 61, 0),
            new Tape(230, 275, 1267, 780, 29, 45, 6),
            new Tape(259, 484, 1210, 765, 24, 43, 7)
        };
        if (args.length != tapes.length) throw new IllegalArgumentException("Expected four templates");
        var dir = new File("mobile-native/app/src/main/res/drawable-nodpi");
        for (int i = 0; i < tapes.length; i++)
            tapes[i].compile(new File(args[i]), new File(dir, "cassette_" + (i+4) + ".webp"));
    }
}

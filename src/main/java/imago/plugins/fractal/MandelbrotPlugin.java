package imago.plugins.fractal;

import java.awt.Color;

import imago.gui.FramePlugin;
import imago.gui.GenericDialog;
import imago.gui.ImagoFrame;
import imago.gui.ImagoGui;
import imago.image.ImageFrame;
import net.sci.array.Array2D;
import net.sci.array.color.RGB8;
import net.sci.array.color.RGB8Array2D;
import net.sci.array.numeric.Float32Array2D;
import net.sci.image.Image;

/**
 * Demonstration plugin for Imago that generates a smooth-colored Mandelbrot
 * fractal as either a 32-bit float image or a 24-bit RGB color image.
 */
public class MandelbrotPlugin implements FramePlugin
{
    private static final double LOG2 = Math.log(2.0);
    private static final double BAILOUT_SQ = 256.0; // Large bailout improves smooth coloring

    @Override
    public void run(ImagoFrame frame, String args)
    {
        // 1. Prompt user for dimensions, bounds, iterations, and output format
        GenericDialog dlg = new GenericDialog(frame, "Mandelbrot Set (Smooth)");
        dlg.addNumericField("Image Width (px):", 800, 0);
        dlg.addNumericField("Image Height (px):", 600, 0);
        dlg.addNumericField("Real Min (X min):", -2.0, 4);
        dlg.addNumericField("Real Max (X max):", 1.0, 4);
        dlg.addNumericField("Imag Min (Y min):", -1.2, 4);
        dlg.addNumericField("Imag Max (Y max):", 1.2, 4);
        dlg.addNumericField("Max Iterations:", 255, 0);
        dlg.addChoice("Output Type:", new String[] { "RGB Color (RGB8)", "32-bit Float (Float32)" }, "RGB Color (RGB8)");

        dlg.showDialog();
        if (dlg.wasCanceled())
        {
            return;
        }

        // 2. Retrieve parameters
        int width = (int) dlg.getNextNumber();
        int height = (int) dlg.getNextNumber();
        double xMin = dlg.getNextNumber();
        double xMax = dlg.getNextNumber();
        double yMin = dlg.getNextNumber();
        double yMax = dlg.getNextNumber();
        int maxIter = (int) dlg.getNextNumber();
        int outputType = dlg.getNextChoiceIndex();

        if (width <= 0 || height <= 0 || maxIter <= 0)
        {
            ImagoGui.showErrorDialog(frame, "Dimensions and iterations must be positive.");
            return;
        }

        // 3. Allocate the chosen CS4J array type
        boolean isRgb = (outputType == 0);
        RGB8Array2D rgbArray = isRgb ? RGB8Array2D.create(width, height) : null;
        Float32Array2D floatArray = !isRgb ? Float32Array2D.create(width, height) : null;

        double dx = (xMax - xMin) / (width - 1);
        double dy = (yMax - yMin) / (height - 1);

        // 4. Compute smooth escape-time values
        for (int py = 0; py < height; py++)
        {
            double cImag = yMin + py * dy;
            for (int px = 0; px < width; px++)
            {
                double cReal = xMin + px * dx;

                double zReal = 0.0;
                double zImag = 0.0;
                double magSq = 0.0;
                int iter = 0;

                while ((magSq <= BAILOUT_SQ) && (iter < maxIter))
                {
                    double nextReal = zReal * zReal - zImag * zImag + cReal;
                    zImag = 2.0 * zReal * zImag + cImag;
                    zReal = nextReal;
                    magSq = zReal * zReal + zImag * zImag;
                    iter++;
                }

                // Normalized continuous iteration count
                double smoothIter = 0.0;
                if (iter < maxIter)
                {
                    double logZn = Math.log(magSq) / 2.0;
                    double nu = Math.log(logZn / LOG2) / LOG2;
                    smoothIter = iter + 1.0 - nu;
                }

                if (isRgb)
                {
                    if (iter == maxIter)
                    {
                        rgbArray.set(px, py, RGB8.BLACK);
                    }
                    else
                    {
                        // Map smooth iteration to cyclic HSB palette
                        float hue = (float) ((smoothIter * 0.025) % 1.0);
                        int rgb = Color.HSBtoRGB(hue, 0.85f, 0.95f);
                        rgbArray.set(px, py, RGB8.fromIntCode(rgb));
                    }
                }
                else
                {
                    floatArray.setFloat(px, py, (float) smoothIter);
                }
            }
        }

        // 5. Wrap in an Imago Image and display
        Array2D<?> outputArray = isRgb ? rgbArray : floatArray;
        Image resultImage = new Image(outputArray);
        resultImage.setName(isRgb ? "Mandelbrot_RGB" : "Mandelbrot_Float32");

        ImageFrame.create(resultImage, frame);
    }
}
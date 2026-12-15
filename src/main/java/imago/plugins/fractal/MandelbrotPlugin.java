package imago.plugins.fractal;

import java.awt.Color;
import java.util.Map;
import java.util.WeakHashMap;

import imago.gui.FramePlugin;
import imago.gui.GenericDialog;
import imago.gui.ImagoFrame;
import imago.gui.ImagoGui;
import imago.image.ImageFrame;
import imago.image.ImageViewer;
import net.sci.array.Array2D;
import net.sci.array.color.RGB8;
import net.sci.array.color.RGB8Array2D;
import net.sci.array.numeric.Float32Array2D;
import net.sci.geom.geom2d.Bounds2D;
import net.sci.geom.geom2d.Geometry2D;
import net.sci.image.Image;

/**
 * Demonstration plugin for Imago that computes the Mandelbrot set with
 * interactive ROI zooming and optional aspect-ratio locking.
 */
public class MandelbrotPlugin implements FramePlugin
{
    private static final double LOG2 = Math.log(2.0);
    private static final double BAILOUT_SQ = 256.0;

    // Associates each generated Mandelbrot Image with its [xMin, xMax, yMin, yMax] bounds
    private static final Map<Image, double[]> IMAGE_BOUNDS = new WeakHashMap<>();

    @Override
    public void run(ImagoFrame frame, String args)
    {
        // Default full-set parameters (aspect ratio 3.0 : 2.4 = 1.25, matching 800x640)
        int defaultWidth = 800;
        int defaultHeight = 640;
        double xMin = -2.0;
        double xMax = 1.0;
        double yMin = -1.2;
        double yMax = 1.2;
        int defaultIter = 255;

        // Check if invoked from an ImageFrame containing a previously generated Mandelbrot image
        if (frame instanceof ImageFrame)
        {
            ImageFrame imgFrame = (ImageFrame) frame;
            ImageViewer viewer = imgFrame.getImageViewer();
            Image currentImage = viewer.getImage();

            if (currentImage != null && IMAGE_BOUNDS.containsKey(currentImage))
            {
                double[] parentBounds = IMAGE_BOUNDS.get(currentImage);
                int imgW = currentImage.getSize(0);
                int imgH = currentImage.getSize(1);
                defaultWidth = imgW;
                defaultHeight = imgH;

                xMin = parentBounds[0];
                xMax = parentBounds[1];
                yMin = parentBounds[2];
                yMax = parentBounds[3];

                // If the user drew a selection (ROI), map its bounding box to complex coordinates
                Geometry2D selection = (Geometry2D) viewer.getSelection();
                if (selection != null)
                {
                    Bounds2D box = selection.bounds();
                    double pxMin = Math.max(0, box.minX());
                    double pxMax = Math.min(imgW - 1, box.maxX());
                    double pyMin = Math.max(0, box.minY());
                    double pyMax = Math.min(imgH - 1, box.maxY());

                    if (pxMax > pxMin && pyMax > pyMin)
                    {
                        double dx = (parentBounds[1] - parentBounds[0]) / (imgW - 1);
                        double dy = (parentBounds[3] - parentBounds[2]) / (imgH - 1);

                        xMin = parentBounds[0] + pxMin * dx;
                        xMax = parentBounds[0] + pxMax * dx;
                        yMin = parentBounds[2] + pyMin * dy;
                        yMax = parentBounds[2] + pyMax * dy;

                        // Pre-adjust ROI preview bounds to match output aspect ratio
                        double[] locked = adjustBoundsToAspectRatio(xMin, xMax, yMin, yMax, defaultWidth, defaultHeight);
                        xMin = locked[0];
                        xMax = locked[1];
                        yMin = locked[2];
                        yMax = locked[3];

                        // Automatically boost iterations based on magnification
                        double zoomFactor = 3.0 / (xMax - xMin);
                        if (zoomFactor > 1.0)
                        {
                            defaultIter = (int) Math.round(255 + 150 * Math.log10(zoomFactor));
                        }
                    }
                }
            }
        }

        // Display dialog
        GenericDialog dlg = new GenericDialog(frame, "Mandelbrot Set (ROI Zoom)");
        dlg.addNumericField("Image Width (px):", defaultWidth, 0);
        dlg.addNumericField("Image Height (px):", defaultHeight, 0);
        dlg.addNumericField("Real Min (X min):", xMin, 8);
        dlg.addNumericField("Real Max (X max):", xMax, 8);
        dlg.addNumericField("Imag Min (Y min):", yMin, 8);
        dlg.addNumericField("Imag Max (Y max):", yMax, 8);
        dlg.addNumericField("Max Iterations:", defaultIter, 0);
        dlg.addChoice("Output Type:", new String[] { "RGB Color (RGB8)", "32-bit Float (Float32)" }, "RGB Color (RGB8)");
        dlg.addCheckBox("Lock Aspect Ratio", true);

        dlg.showDialog();
        if (dlg.wasCanceled())
        {
            return;
        }

        int width = (int) dlg.getNextNumber();
        int height = (int) dlg.getNextNumber();
        xMin = dlg.getNextNumber();
        xMax = dlg.getNextNumber();
        yMin = dlg.getNextNumber();
        yMax = dlg.getNextNumber();
        int maxIter = (int) dlg.getNextNumber();
        int outputType = dlg.getNextChoiceIndex();
        boolean lockAspect = dlg.getNextBoolean();

        if (width <= 1 || height <= 1 || maxIter <= 0 || xMax <= xMin || yMax <= yMin)
        {
            ImagoGui.showErrorDialog(frame, "Invalid image dimensions, iterations, or complex bounds.");
            return;
        }

        // Enforce isotropic pixel spacing if aspect-ratio locking is enabled
        if (lockAspect)
        {
            double[] adjusted = adjustBoundsToAspectRatio(xMin, xMax, yMin, yMax, width, height);
            xMin = adjusted[0];
            xMax = adjusted[1];
            yMin = adjusted[2];
            yMax = adjusted[3];
        }

        boolean isRgb = (outputType == 0);
        RGB8Array2D rgbArray = isRgb ? RGB8Array2D.create(width, height) : null;
        Float32Array2D floatArray = !isRgb ? Float32Array2D.create(width, height) : null;

        double dx = (xMax - xMin) / (width - 1);
        double dy = (yMax - yMin) / (height - 1);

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

        Array2D<?> outputArray = isRgb ? rgbArray : floatArray;
        Image resultImage = new Image(outputArray);
        resultImage.setName(isRgb ? "Mandelbrot_RGB" : "Mandelbrot_Float32");

        // Store the exact rendered bounds so subsequent ROI selections remain accurate
        IMAGE_BOUNDS.put(resultImage, new double[] { xMin, xMax, yMin, yMax });

        ImageFrame.create(resultImage, frame);
    }

    /**
     * Expands either the real or imaginary span around its midpoint so that the
     * complex-plane aspect ratio matches the target pixel grid aspect ratio.
     */
    private static double[] adjustBoundsToAspectRatio(
            double xMin, double xMax, double yMin, double yMax, int width, int height)
    {
        double targetAspect = (double) (width - 1) / (double) (height - 1);
        double realSpan = xMax - xMin;
        double imagSpan = yMax - yMin;
        double currentAspect = realSpan / imagSpan;

        if (currentAspect < targetAspect)
        {
            // ROI is too tall/narrow: widen the real (X) axis around its center
            double xCenter = 0.5 * (xMin + xMax);
            double halfWidth = 0.5 * imagSpan * targetAspect;
            xMin = xCenter - halfWidth;
            xMax = xCenter + halfWidth;
        }
        else if (currentAspect > targetAspect)
        {
            // ROI is too wide/short: expand the imaginary (Y) axis around its center
            double yCenter = 0.5 * (yMin + yMax);
            double halfHeight = 0.5 * realSpan / targetAspect;
            yMin = yCenter - halfHeight;
            yMax = yCenter + halfHeight;
        }

        return new double[] { xMin, xMax, yMin, yMax };
    }
}

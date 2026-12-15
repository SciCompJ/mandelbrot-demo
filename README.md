# Mandelbrot Plugin Imago

Simple plugin demonstrating computation of Mandelbrot fractal using Imago library and CS4J array package.

![Computing Mandelbrot fractal with Imago](doc/images/mandelbrot.png)

## Installation

* Download the latest jar file, or clone and compile the project
* put mandelbrot.jar file into plugin directory of current Imago installation
* restart Imago
* Run the plugin by clicking the "Plugins -> Demos -> Fractal -> Mandelbrot" menu
  
## Usage

The plugin can zoom in generated images

1. Generate Base Image: Run Plugins -> Mandelbrot Set (ROI Zoom) to render the full Mandelbrot set.
2. Draw a Selection: Select Imago's Rectangle (or Polygon/Ellipse) selection tool in the toolbar and drag a box over a feature of interest (such as Seahorse Valley).
3. Zoom In: With that image window focused, run Mandelbrot Set (ROI Zoom) again. The dialog automatically populates with the complex coordinates of your ROI and scales Max Iterations to preserve detail.

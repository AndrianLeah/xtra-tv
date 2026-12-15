# The opening's light

`core/designsystem/src/main/res/drawable-nodpi/opening_beams.webp` is the light of `beams-source.svg` (the four pieces of
glass of the screen in 0.3.1's icon, each in its colour) carried outwards. The shadows between them draw the X of Xtra.

Made in PhotoCraft at 1920×1080, 16 bits:

1. Radial Blur, zoom, 100, centre (0.5, 0.3713), twice.
2. A copy of it: the same blur twice more, Gaussian Blur 10, Linear Dodge (Add), 90 %.
3. Clouds (seed 11, #FFFFFF to #3A3A3A), Multiply, 55 %.
4. Flatten, Add Noise 0.5 gaussian monochromatic.

Then cropped to x 222–1698, y 0–830 (the X in the middle of the screen) and scaled to 960×540 with a dither of one
level, so that its dark tones show no bands; lossless WebP.

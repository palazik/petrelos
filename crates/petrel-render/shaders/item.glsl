// One thing on the screen. The same layout as `Item` in scene.rs.
struct Item {
    vec4 rect;  // x, y, width, height in pixels
    vec4 clip;  // left, top, right, bottom
    vec4 fill;  // colour, not premultiplied
    vec4 lit;   // colour of the lit part
    vec4 look;  // corner radius (of a letter: 1 if it is turned), kind + 8 * (mask + 1), blur level behind it (see NONE, OF_VEIL), opacity
    vec4 more;  // depends on the kind
};
const int SHAPE = 0;   // more: light centre x, y, reach, and 1 for round light or 2 for light from the left
const int GLYPH = 1;   // more: place in the atlas
const int PICTURE = 2; // more: zoom, 1 if it is turned, -, what is shown (see below). In a ring, 0
const int FUSED = 3;   // more: first member, how many, how far they reach for each other
const int SHADOW = 4;  // more: softness
const int MEMBER = 5;  // read by FUSED or as a mask, draws nothing itself
const int LINE = 6;    // more: from x, y to x, y; the radius is half its width
const int VEIL = 7;    // more: how much of the soft picture is seen. Always a ring

// The last number of a picture: 0 the wallpaper on the whole screen, 1 all of it in the shape, 2 a photo,
// 3 a part of the sheet, which `lit` tells: left, top, right, bottom.
const float OF_SHEET = 3.0;

// Blur levels below zero: no glass. From here on: as soft as the veil is.
const float OF_VEIL = 100.0;

layout(std430, set = 0, binding = 0) readonly buffer Items { Item items[]; };
layout(push_constant) uniform Screen {
    vec2 size;   // in pixels of the screen, also when the picture that is drawn is smaller
    float scale; // pixels per point
    float pixel; // how many pixels of the screen one pixel of the picture is wide: 1, 2 or 4
    vec4 hole;   // left, top, right, bottom: what rings leave out, because something covers it
    float first; // the level that the picture behind begins with
    float zoom;  // how much larger than the screen it is shown
    mat3 tone;   // what the whole screen does to all colours. It works on each item, because blending is linear
} screen;

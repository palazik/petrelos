#version 460
// SPDX-License-Identifier: GPL-3.0-or-later
// A photo as the wallpaper. It fills the screen, and what does not fit is cut off evenly.
layout(set = 0, binding = 0) uniform sampler2D photo;
layout(push_constant) uniform Crop {
    vec2 from; // the part of the plate that is shown
    vec2 size;
    vec2 most; // the last places with pixels of this photo
} crop;
layout(location = 0) in vec2 uv;
layout(location = 0) out vec4 color;
void main() {
    vec3 c = texture(photo, min(crop.from + uv * crop.size, crop.most)).rgb;
    // The time and the names of apps are bright, and have to be readable on a bright photo.
    float shade = 0.30 * (1.0 - smoothstep(0.0, 0.30, uv.y)) + 0.34 * smoothstep(0.55, 1.0, uv.y);
    color = vec4(c * (1.0 - shade), 1.0);
}

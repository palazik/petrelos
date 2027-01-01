#version 460
// SPDX-License-Identifier: GPL-3.0-or-later
#extension GL_GOOGLE_include_directive : require
#include "item.glsl"
#include "blur.glsl"
layout(set = 0, binding = 1) uniform sampler2D atlas;
layout(set = 0, binding = 2) uniform sampler2D behind; // each level is blurred twice as far
layout(set = 0, binding = 3) uniform sampler2D soft;   // what the veil shows
layout(location = 0) flat in int index;
layout(location = 1) in vec2 at;
layout(location = 2) flat in int mask;
layout(location = 0) out vec4 color;

// Distance to a rounded box. Its corners ease into the sides, except on a circle or a pill.
float box(vec2 p, vec2 half_size, float radius) {
    float most = min(half_size.x, half_size.y);
    radius = min(radius, most);
    float round = radius / max(most, 0.001);
    float power = mix(2.7, 2.0, smoothstep(0.75, 1.0, round));
    radius = min(radius * mix(1.22, 1.0, smoothstep(0.75, 1.0, round)), most);
    vec2 q = abs(p) - half_size + radius;
    vec2 o = max(q, 0.0);
    float outside = (o.x > 0.0 && o.y > 0.0) ? pow(pow(o.x, power) + pow(o.y, power), 1.0 / power) : max(o.x, o.y);
    return min(max(q.x, q.y), 0.0) + outside - radius;
}

// Two shapes that flow together where they come within `reach`.
float fuse(float a, float b, float reach) {
    float h = max(reach - abs(a - b), 0.0) / reach;
    return min(a, b) - h * h * h * reach / 6.0;
}

// Breaks up the bands that slow gradients get on a screen with 8 bits per colour.
float grain() { return (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0; }

// Where a point is in a rectangle, from 0 to 1. In a turned one, right is down and up is right.
vec2 within(vec2 p, vec4 rect, bool turned) {
    vec2 to = (p - rect.xy) / rect.zw;
    return turned ? vec2(to.y, 1.0 - to.x) : to;
}

float letter(vec2 uv) { return textureLod(atlas, uv / vec2(textureSize(atlas, 0)), 0.0).r; }

void draw() {
    Item item = items[index];
    int kind = int(item.look.y) & 7;
    float opacity = item.look.w;
    if (mask >= 0) {
        vec4 r = items[mask].rect;
        opacity *= clamp(0.5 - box(at - r.xy - r.zw * 0.5, r.zw * 0.5, items[mask].look.x) / screen.pixel, 0.0, 1.0);
        if (opacity <= 0.0) discard;
    }
    if (kind == VEIL) {
        // What is there stays as far as neither the soft picture nor the tint covers it.
        float seen = item.more.x, tint = item.fill.a;
        vec3 c = seen > 0.0 ? textureLod(soft, at / screen.size, 0.0).rgb * seen * (1.0 - tint) : vec3(0.0);
        color = vec4(c + item.fill.rgb * tint + grain(), 1.0 - (1.0 - seen) * (1.0 - tint));
        return;
    }
    vec2 half_size = item.rect.zw * 0.5, p = at - item.rect.xy - half_size;

    if (kind == GLYPH) {
        vec2 uv = mix(item.more.xy, item.more.zw, within(at, item.rect, item.look.x > 0.5));
        float a = 0.0;
        if (screen.pixel > 1.0) {
            // Many pixels of the letter are in one of these. Four reads, each in the middle of four, are enough.
            vec2 step = (item.more.zw - item.more.xy) / (item.look.x > 0.5 ? item.rect.wz : item.rect.zw) * screen.pixel * 0.25;
            for (int i = 0; i < 4; i++) {
                vec2 to = uv + vec2((i & 1) * 2 - 1, (i & 2) - 1) * step;
                a += letter(clamp(to, item.more.xy + 0.5, item.more.zw - 0.5)) * 0.25; // not its neighbours
            }
        } else a = letter(uv);
        a *= item.fill.a * opacity;
        color = vec4(item.fill.rgb * a, a);
        return;
    }
    if (kind == LINE) {
        vec2 along = item.more.zw - item.more.xy, from = at - item.more.xy;
        float t = clamp(dot(from, along) / max(dot(along, along), 1e-4), 0.0, 1.0);
        float a = clamp(0.5 + (item.look.x - distance(from, along * t)) / screen.pixel, 0.0, 1.0) * item.fill.a * opacity;
        if (a <= 0.0) discard;
        color = vec4(item.fill.rgb * a, a);
        return;
    }
    if (kind == SHADOW) {
        float d = box(p, half_size, item.look.x), soft = item.more.x;
        float a = 1.0 - smoothstep(-soft, soft, d);
        a *= a * item.fill.a * opacity;
        color = vec4(item.fill.rgb * a, a);
        return;
    }
    if (kind == PICTURE) {
        float cut = item.look.x > 0.0 ? clamp(0.5 - box(p, half_size, item.look.x) / screen.pixel, 0.0, 1.0) : 1.0;
        cut *= opacity;
        if (item.more.w > OF_SHEET - 0.5) {
            // Its colours are premultiplied.
            color = textureLod(behind, mix(item.lit.xy, item.lit.zw, within(at, item.rect, item.more.y > 0.5)), 0.0) * cut;
            return;
        }
        vec2 uv = item.more.w > 0.5 ? (at - item.rect.xy) / item.rect.zw : (at / screen.size - 0.5) / item.more.x + 0.5;
        vec3 c = mix(textureLod(behind, uv, log2(screen.pixel)).rgb, item.fill.rgb, item.fill.a);
        color = vec4((c + grain()) * cut, cut);
        return;
    }

    float d;
    if (kind == FUSED) {
        d = 1e5;
        int first = int(item.more.x), count = int(item.more.y);
        for (int i = first; i < first + count; i++) {
            vec4 r = items[i].rect;
            if (r.z > 1.0 && r.w > 1.0) d = fuse(d, box(at - r.xy - r.zw * 0.5, r.zw * 0.5, items[i].look.x), item.more.z);
        }
    } else {
        d = box(p, half_size, item.look.x);
    }
    vec2 slope = vec2(dFdx(d), dFdy(d));
    float cover = clamp(0.5 - d / max(length(slope), 0.35), 0.0, 1.0);
    if (cover <= 0.0) discard;
    if (screen.pixel > 1.0) {
        // What is thinner than a pixel must not count as one.
        float thin = min(item.rect.z, item.rect.w);
        if (thin < screen.pixel) cover *= 4.0 * screen.pixel * thin / ((screen.pixel + thin) * (screen.pixel + thin));
    }

    vec4 paint = item.fill;
    if (kind == SHAPE && item.more.w > 0.5) {
        float reach = item.more.z, edge;
        if (item.more.w < 1.5) edge = distance(at, item.more.xy) - reach;
        else edge = at.x - item.more.x;
        float soft = item.more.w < 1.5 ? max(reach * 0.18, 1.0) : 0.6;
        float light = 1.0 - smoothstep(-soft, soft, edge);
        paint = mix(paint, item.lit, light);
    }
    vec3 c = paint.rgb;
    float a = paint.a;
    if (item.look.z >= 0.0) {
        vec2 uv = at / screen.size;
        vec3 b = item.look.z >= OF_VEIL ? textureLod(soft, uv, 0.0).rgb : blurred(behind, (uv - 0.5) / screen.zoom + 0.5, item.look.z - screen.first);
        b = max(mix(vec3(dot(b, vec3(0.299, 0.587, 0.114))), b, 1.25), 0.0);
        c = mix(b, paint.rgb, paint.a);
        a = 1.0;
        // The edge catches light from above.
        vec2 n = slope / max(length(slope), 1e-4);
        float rim = smoothstep(-1.5 * screen.scale, 0.0, d);
        c += rim * (0.035 + 0.10 * max(-n.y, 0.0));
    }
    a *= cover * opacity;
    color = vec4((c + grain()) * a, a);
}

void main() {
    draw();
    color.rgb = max(screen.tone * color.rgb, 0.0);
}

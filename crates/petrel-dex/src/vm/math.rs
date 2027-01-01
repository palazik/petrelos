// SPDX-License-Identifier: GPL-3.0-or-later
pub(super) fn float(x: i64) -> f32 {
    f32::from_bits(x as u32)
}
pub(super) fn double(x: i64) -> f64 {
    f64::from_bits(x as u64)
}
pub(super) fn bits(x: f32) -> i64 {
    x.to_bits() as i32 as i64
}
pub(super) fn wide(x: f64) -> i64 {
    x.to_bits() as i64
}
pub(super) fn unary(op: usize, x: i64) -> i64 {
    let i = x as i32;
    match op {
        123 => i.wrapping_neg() as i64,
        124 => !i as i64,
        125 => x.wrapping_neg(),
        126 => !x,
        127 => bits(-float(x)),
        128 => wide(-double(x)),
        129 => i as i64,
        130 => bits(i as f32),
        131 => wide(i as f64),
        132 => i as i64,
        133 => bits(x as f32),
        134 => wide(x as f64),
        135 => float(x) as i32 as i64,
        136 => float(x) as i64,
        137 => wide(float(x) as f64),
        138 => double(x) as i32 as i64,
        139 => double(x) as i64,
        140 => bits(double(x) as f32),
        141 => x as i8 as i64,
        142 => x as u16 as i64,
        _ => x as i16 as i64,
    }
}
pub(super) fn binary(op: usize, x: i64, y: i64) -> i64 {
    let (a, b) = (x as i32, y as i32);
    let (f, g) = (float(x), float(y));
    let (d, e) = (double(x), double(y));
    match op {
        144..=154 => {
            (match op {
                144 => a.wrapping_add(b),
                145 => a.wrapping_sub(b),
                146 => a.wrapping_mul(b),
                147 => a.wrapping_div(b),
                148 => a.wrapping_rem(b),
                149 => a & b,
                150 => a | b,
                151 => a ^ b,
                152 => a.wrapping_shl(b as u32),
                153 => a.wrapping_shr(b as u32),
                _ => (a as u32).wrapping_shr(b as u32) as i32,
            }) as i64
        }
        155 => x.wrapping_add(y),
        156 => x.wrapping_sub(y),
        157 => x.wrapping_mul(y),
        158 => x.wrapping_div(y),
        159 => x.wrapping_rem(y),
        160 => x & y,
        161 => x | y,
        162 => x ^ y,
        163 => x.wrapping_shl(b as u32),
        164 => x.wrapping_shr(b as u32),
        165 => (x as u64).wrapping_shr(b as u32) as i64,
        166 => bits(f + g),
        167 => bits(f - g),
        168 => bits(f * g),
        169 => bits(f / g),
        170 => bits(f % g),
        171 => wide(d + e),
        172 => wide(d - e),
        173 => wide(d * e),
        174 => wide(d / e),
        _ => wide(d % e),
    }
}

use jni::objects::{JByteArray, JClass};
use jni::sys::{jfloat, jfloatArray, jint, jintArray};
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};

fn compute_luminance_stats(bytes: &[u8]) -> [f32; 3] {
    if bytes.is_empty() {
        return [0.0, 0.0, 0.0];
    }
    let mut sum: u64 = 0;
    let mut under: u64 = 0;
    let mut over: u64 = 0;
    for &b in bytes {
        sum += b as u64;
        if b < 16 {
            under += 1;
        } else if b > 235 {
            over += 1;
        }
    }
    let len = bytes.len() as f32;
    [
        sum as f32 / len,
        under as f32 / len,
        over as f32 / len,
    ]
}

fn compute_histogram(bytes: &[u8]) -> [i32; 256] {
    let mut hist = [0i32; 256];
    for &b in bytes {
        hist[b as usize] += 1;
    }
    hist
}

fn compute_leveler(ax: f32, ay: f32, az: f32, prev_angle: f32, alpha: f32) -> [f32; 2] {
    if !ax.is_finite() || !ay.is_finite() || !az.is_finite() || !prev_angle.is_finite() {
        return [prev_angle.clamp(-180.0, 180.0), 0.0];
    }
    let a = alpha.clamp(0.0, 1.0);
    let raw_roll = ax.atan2(ay).to_degrees();
    let smoothed = prev_angle + a * (raw_roll - prev_angle);
    let pitch = (-az).atan2((ax * ax + ay * ay).sqrt()).to_degrees();
    [smoothed, pitch]
}

fn compute_leveler_metrics(orientation: i32, length: f32) -> [f32; 4] {
    let normalized = orientation.rem_euclid(360);
    let o = normalized % 90;
    let is_level = if o < 2 || (90 - o) < 2 { 1.0 } else { 0.0 };
    let is_landscape = if (45..=134).contains(&normalized) || (225..=314).contains(&normalized) {
        1.0
    } else {
        0.0
    };
    let radians = -((normalized as f32 / 180.0) * std::f32::consts::PI);
    let w_offset = radians.cos() * length;
    let h_offset = radians.sin() * length;
    [is_level, is_landscape, w_offset, h_offset]
}

fn compute_exif_transform(orientation: i32) -> [i32; 2] {
    match orientation {
        2 => [0, 1],
        3 => [180, 0],
        4 => [180, 1],
        5 => [270, 1],
        6 => [90, 0],
        7 => [90, 1],
        8 => [270, 0],
        _ => [0, 0],
    }
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_averageLuminance(
    env: JNIEnv,
    _class: JClass,
    y_plane: JByteArray,
) -> jfloat {
    catch_unwind(AssertUnwindSafe(|| {
        let bytes = match env.convert_byte_array(y_plane) {
            Ok(b) if !b.is_empty() => b,
            _ => return 0.0,
        };
        compute_luminance_stats(&bytes)[0]
    }))
    .unwrap_or(0.0)
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_analyzeLuminanceStats(
    env: JNIEnv,
    _class: JClass,
    y_plane: JByteArray,
) -> jfloatArray {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let stats = match env.convert_byte_array(y_plane) {
            Ok(b) => compute_luminance_stats(&b),
            Err(_) => [0.0, 0.0, 0.0],
        };
        let arr = env.new_float_array(3).ok()?;
        env.set_float_array_region(&arr, 0, &stats).ok()?;
        Some(arr.into_raw())
    }));
    match result {
        Ok(Some(ptr)) => ptr,
        _ => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_luminanceHistogram(
    env: JNIEnv,
    _class: JClass,
    y_plane: JByteArray,
) -> jintArray {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let hist = match env.convert_byte_array(y_plane) {
            Ok(b) => compute_histogram(&b),
            Err(_) => [0i32; 256],
        };
        let arr = env.new_int_array(256).ok()?;
        env.set_int_array_region(&arr, 0, &hist).ok()?;
        Some(arr.into_raw())
    }));
    match result {
        Ok(Some(ptr)) => ptr,
        _ => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_smoothLeveler(
    env: JNIEnv,
    _class: JClass,
    ax: jfloat,
    ay: jfloat,
    az: jfloat,
    prev_angle: jfloat,
    alpha: jfloat,
) -> jfloatArray {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let vals = compute_leveler(ax, ay, az, prev_angle, alpha);
        let arr = env.new_float_array(2).ok()?;
        env.set_float_array_region(&arr, 0, &vals).ok()?;
        Some(arr.into_raw())
    }));
    match result {
        Ok(Some(ptr)) => ptr,
        _ => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_levelerMetrics(
    env: JNIEnv,
    _class: JClass,
    orientation: jint,
    length: jfloat,
) -> jfloatArray {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let vals = compute_leveler_metrics(orientation, length);
        let arr = env.new_float_array(4).ok()?;
        env.set_float_array_region(&arr, 0, &vals).ok()?;
        Some(arr.into_raw())
    }));
    match result {
        Ok(Some(ptr)) => ptr,
        _ => std::ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "system" fn Java_org_lineageos_aperture_RustCore_exifTransform(
    env: JNIEnv,
    _class: JClass,
    orientation: jint,
) -> jintArray {
    let result = catch_unwind(AssertUnwindSafe(|| {
        let vals = compute_exif_transform(orientation);
        let arr = env.new_int_array(2).ok()?;
        env.set_int_array_region(&arr, 0, &vals).ok()?;
        Some(arr.into_raw())
    }));
    match result {
        Ok(Some(ptr)) => ptr,
        _ => std::ptr::null_mut(),
    }
}

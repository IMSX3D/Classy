// Refraction algorithm reference: Kyant0/AndroidLiquidGlass (backdrop) (Apache-2.0).
package com.imsx3d.classy.ui.classy.glass

import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.runtimeShaderEffect

internal fun BackdropEffectScope.navigationCapsuleLens(bounds: Rect, height: Float,
    amount: Float, depth: Boolean, insideOnly: Boolean = false, directional: Boolean = false,
    magnification: Float = 1f) {
    if (!directional && !insideOnly && magnification == 1f && bounds == Rect(Offset.Zero,size)) {lens(height,amount,depth);return}
    if (Build.VERSION.SDK_INT < 33 || bounds.isEmpty || height <= 0f || amount <= 0f) return
    if (padding > 0f) padding=(padding-height).coerceAtLeast(0f)
    val shaderKey = if (insideOnly) "ClassyMovingNavigationSeat" else "ClassyNavigationCapsule"
    runtimeShaderEffect(shaderKey, NavigationRefraction, "content") {
        setFloatUniform("size",bounds.width,bounds.height)
        setFloatUniform("offset",-padding-bounds.left,-padding-bounds.top)
        val r=bounds.minDimension/2f
        setFloatUniform("cornerRadii",r,r,r,r)
        setFloatUniform("refractionHeight",height)
        setFloatUniform("refractionAmount", -amount)
        setFloatUniform("depthEffect",if(depth) 1f else 0f)
        setFloatUniform("insideOnly", if (insideOnly) 1f else 0f)
        setFloatUniform("directional", if (directional) 1f else 0f)
        setFloatUniform("magnification", magnification)
    }
}

internal fun BackdropEffectScope.navigationHeldPrism(bounds: Rect, shell: Rect, band: Float, lift: Float,
    softRim: Boolean) {
    if (Build.VERSION.SDK_INT < 33 || bounds.isEmpty || shell.isEmpty || band <= 0f || lift <= 0f) return
    if (padding > 0f) padding = (padding - band).coerceAtLeast(0f)
    runtimeShaderEffect("ClassyNavigationHeldPrism", NavigationHeldPrism, "content") {
        setFloatUniform("lensHalfSize", bounds.width / 2f, bounds.height / 2f)
        setFloatUniform("lensCenter", bounds.center.x + padding, bounds.center.y + padding)
        setFloatUniform("shellHalfSize", shell.width / 2f, shell.height / 2f)
        setFloatUniform("shellCenter", shell.center.x + padding, shell.center.y + padding)
        setFloatUniform("band", band)
        setFloatUniform("rimStrength", if (softRim) .55f else 1f)
        setFloatUniform("lift", lift)
    }
}

internal fun BackdropEffectScope.navigationHeldPhotoCenter(bounds: Rect, shell: Rect, band: Float,
    lift: Float, inkBoundary: Float, lightInk: Boolean) {
    if (Build.VERSION.SDK_INT < 33 || band <= 0f) return
    runtimeShaderEffect("ClassyNavigationHeldPhotoCenter", NavigationHeldPhotoCenter, "content") {
        setFloatUniform("lensHalfSize", bounds.width / 2f, bounds.height / 2f)
        setFloatUniform("lensCenter", bounds.center.x + padding, bounds.center.y + padding)
        setFloatUniform("shellHalfSize", shell.width / 2f, shell.height / 2f)
        setFloatUniform("shellCenter", shell.center.x + padding, shell.center.y + padding)
        setFloatUniform("band", band)
        setFloatUniform("lift", lift)
        setFloatUniform("inkBoundary", inkBoundary)
        setFloatUniform("lightInk", if (lightInk) 1f else 0f)
    }
}

private const val RoundedDistance = """

float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x > 0.0 || cornerCoord.y > 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

private const val NavigationRefraction = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float insideOnly;
uniform float directional;
uniform float magnification;
""" + RoundedDistance + """

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(coord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (insideOnly > 0.0 && sd >= 0.5) return content.eval(coord);
    float2 magnifiedCoord = coord + centeredCoord * (1.0 / magnification - 1.0);
    if (-sd >= refractionHeight) return content.eval(magnifiedCoord);
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));

    float incidence = dot(grad, normalize(float2(-0.45, -1.0)));
    float directionalWeight = 0.27 + 0.73 * smoothstep(-0.45, 0.87, incidence);
    float2 refractedCoord = magnifiedCoord + d * grad * mix(1.0, directionalWeight, directional);
    if (insideOnly == 0.0) return content.eval(refractedCoord);
    float coverage = 1.0 - smoothstep(-0.5, 0.5, sdRoundedRect(centeredCoord, halfSize, radius));
    return mix(content.eval(coord), content.eval(refractedCoord), half(coverage));
}
"""

private const val HeldLensFootprint = """
uniform float2 lensHalfSize;
uniform float2 lensCenter;
uniform float2 shellHalfSize;
uniform float2 shellCenter;
uniform float band;
uniform float lift;
""" + RoundedDistance + """

float easedWeight(float distance) {
    float weight = clamp(distance, 0.0, 1.0);
    return weight * weight * weight * (weight * (weight * 6.0 - 15.0) + 10.0);
}
"""

private const val NavigationHeldPhotoCenter = """
uniform shader content;
uniform float inkBoundary;
uniform float lightInk;
""" + HeldLensFootprint + """

half4 main(float2 coord) {
    if (lift <= 0.0 || min(lensHalfSize.x, lensHalfSize.y) <= 0.0 || min(shellHalfSize.x, shellHalfSize.y) <= 0.0) {
        return half4(0.0);
    }
    float2 lensPoint = coord - lensCenter;
    float2 normalized = lensPoint / lensHalfSize;
    float curvature = max(0.0, 1.0 - dot(normalized, normalized));
    float shellDepth = -sdRoundedRect(coord - shellCenter, shellHalfSize, min(shellHalfSize.x, shellHalfSize.y));
    float interior = curvature * curvature * easedWeight((shellDepth / band - 0.35) / 0.65);
    if (interior <= 0.0) return half4(0.0);

    half4 photo = content.eval(coord - lensPoint * (0.085 * curvature * lift));
    float coverage = smoothstep(0.98, 1.0, photo.a);
    if (coverage <= 0.0) return half4(0.0);
    float3 rgb = clamp(float3(photo.rgb) / photo.a, 0.0, 1.0);
    float3 linear = mix(rgb / 12.92, pow((rgb + 0.055) / 1.055, float3(2.4)), step(float3(0.04045), rgb));
    float brightness = dot(linear, float3(0.2126, 0.7152, 0.0722));
    if (lightInk > 0.5) {
        float rolloff = max(0.0001, inkBoundary * 0.18);
        float excess = brightness - inkBoundary;
        float knee = clamp(excess + rolloff, 0.0, 2.0 * rolloff);
        float target = min(inkBoundary, brightness - knee * knee / (4.0 * rolloff));
        linear *= clamp(target / max(0.0001, brightness), 0.0, 1.0);
    } else {
        linear = mix(linear, float3(1.0), clamp((inkBoundary - brightness) / max(0.0001, 1.0 - brightness), 0.0, 1.0));
    }
    float3 color = mix(linear * 12.92, 1.055 * pow(linear, float3(1.0 / 2.4)) - 0.055,
        step(float3(0.0031308), linear));
    half alpha = half(0.72 * lift * interior * coverage);
    return half4(half3(color) * alpha, alpha);
}
"""

private const val NavigationHeldPrism = """
uniform shader content;
uniform float rimStrength;
""" + HeldLensFootprint + """

half4 main(float2 coord) {
    float2 lensPoint = coord - lensCenter;
    float lensRadius = min(lensHalfSize.x, lensHalfSize.y);
    float lensDepth = -sdRoundedRect(lensPoint, lensHalfSize, lensRadius);
    if (lensDepth <= 0.0) return content.eval(coord);

    float support = easedWeight(lensDepth / band);
    float2 magnified = coord - lensPoint * (0.22 * support * lift);
    float2 lensNormal = gradSdRoundedRect(lensPoint, lensHalfSize, lensRadius);
    float shoulder = 4.0 * support * (1.0 - support);
    float2 samplePoint = magnified + lensNormal * (band * 0.34 * shoulder * lift);

    float2 shellPoint = coord - shellCenter;
    float shellRadius = min(shellHalfSize.x, shellHalfSize.y);
    float shellDepth = abs(sdRoundedRect(shellPoint, shellHalfSize, shellRadius));
    if (shellDepth < band * 1.65) {
        float shellWeight = 1.0 - easedWeight((shellDepth / band - 0.58) / 1.05);
        float shellSupport = easedWeight(lensDepth / (band * 0.88));
        float2 shellNormal = gradSdRoundedRect(shellPoint, shellHalfSize, shellRadius);
        float cap = shellNormal.x * shellNormal.x;
        float shellBend = mix(0.58, 0.22, cap);
        float2 shellSample = coord + shellNormal * (band * shellBend * shellSupport * lift);
        samplePoint = mix(samplePoint, shellSample, shellWeight);
    }

    half4 transmitted = content.eval(samplePoint);
    float sampleShellDistance = sdRoundedRect(samplePoint - shellCenter, shellHalfSize, shellRadius);
    float shellGap = smoothstep(0.0, band * 0.18, sampleShellDistance);
    float contourShade = shellGap * (1.0 - easedWeight(lensDepth / (band * 0.88)));
    half3 luminanceWeights = half3(0.2126, 0.7152, 0.0722);
    float terminalOffset = lensCenter.x - shellCenter.x;
    float terminalGap = shellHalfSize.x - abs(terminalOffset) - lensHalfSize.x;
    float terminal = 1.0 - easedWeight(terminalGap / (band * 1.6));
    float shoulderFacing = smoothstep(0.10, 0.76, lensNormal.x * sign(terminalOffset));
    float terminalShoulder = terminal * shoulderFacing * (1.0 - smoothstep(0.90, 1.0, abs(lensNormal.x)));
    float darkSource = 1.0 - smoothstep(0.18, 0.56, dot(transmitted.rgb, luminanceWeights));
    float gapShade = mix(0.29, 0.43 + 0.11 * terminalShoulder, darkSource);
    float curvedShoulder = smoothstep(0.12, 0.64, abs(lensNormal.x));
    float shoulderShade = gapShade * mix(0.28, 1.0, curvedShoulder);
    transmitted.rgb *= half(1.0 - shoulderShade * contourShade * lift * rimStrength);
    float rim = rimStrength * smoothstep(0.0, band * 0.09, lensDepth) * (1.0 - smoothstep(band * 0.09, band * 0.38, lensDepth));
    if (rim <= 0.0) return transmitted;

    half4 grazingRay = content.eval(samplePoint - lensNormal * (band * 0.72 * lift));
    float contrast = abs(dot(grazingRay.rgb - transmitted.rgb, luminanceWeights));
    half transmission = half(rim * lift * mix(0.18, 0.58, smoothstep(0.012, 0.16, contrast)));
    half4 edge = mix(transmitted, grazingRay, transmission);

    float key = max(0.0, dot(lensNormal, float2(-0.10, -0.9950)));
    float fill = max(0.0, dot(lensNormal, float2(0.08, 0.9968)));
    float side = lensNormal.x * lensNormal.x;
    float shoulderReflection = 0.12 * terminalShoulder * max(key, fill);
    half reflection = half(rim * lift * (0.22 * key * key * key + 0.11 * fill * fill * fill + shoulderReflection));
    float darkArc = max(0.0, dot(lensNormal, normalize(float2(0.72, 0.69))));
    half attenuation = half(rim * lift * (0.29 * side * side + 0.12 * darkArc * darkArc));
    half3 rimColor = edge.rgb * (half(1.0) - attenuation);
    return half4(mix(rimColor, half3(edge.a), reflection), edge.a);
}
"""

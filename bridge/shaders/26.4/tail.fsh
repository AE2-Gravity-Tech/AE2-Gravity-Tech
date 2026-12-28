
#undef main
#undef fragColor

void main() {
    paint();
#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, painted.a);
#elif defined(OIT_ACCUMULATE)
    fragColor = sampleColorForAccumulation(painted);
#else
    fragColor = painted;
#endif
}

#pragma once

#include <net.h>

#include <cstdint>
#include <vector>

class ProbeValues {
public:
    float next();

private:
    uint32_t state = 1;
};

/** Weights for a probe net, in the order its layers read them, from [ProbeValues] so every run builds the same net. */
class ProbeWeights {
public:
    explicit ProbeWeights(ProbeValues& values) : values(values) {}

    void convolution(int outputs, int inputs);
    void matrix(int outputs, int inputs);
    void attention(int width);
    void layerNorm(int size);

    const std::vector<uint32_t>& data() const { return words; }

private:
    void tagged(int count, float scale);
    void plain(int count, float scale, float offset = 0.f);
    void push(float value);

    ProbeValues& values;
    std::vector<uint32_t> words;
};

bool loadProbe(ncnn::Net& net, const char* param, const ProbeWeights& weights, int threads, bool halfPrecision, bool gpu);

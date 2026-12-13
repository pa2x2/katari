#pragma once

#include <layer.h>

class MultiScaleDeformableAttention : public ncnn::Layer {
public:
    MultiScaleDeformableAttention();

    int load_param(const ncnn::ParamDict& pd) override;

    int forward(const std::vector<ncnn::Mat>& bottoms, std::vector<ncnn::Mat>& tops,
                const ncnn::Option& opt) const override;

private:
    int heads = 0;
    int points = 0;
    std::vector<int> levelSizes;
};

ncnn::Layer* multiScaleDeformableAttentionCreator(void* userdata);

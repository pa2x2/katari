#pragma once

#include <layer.h>

class TopKGather : public ncnn::Layer {
public:
    TopKGather();

    int load_param(const ncnn::ParamDict& pd) override;

    int forward(const std::vector<ncnn::Mat>& bottoms, std::vector<ncnn::Mat>& tops,
                const ncnn::Option& opt) const override;

private:
    int k = 0;
};

ncnn::Layer* topKGatherCreator(void* userdata);

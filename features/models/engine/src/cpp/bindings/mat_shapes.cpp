#include "bindings/mat_shapes.h"

ncnn::Mat createMat(const std::vector<int>& shape) {
    const size_t elemsize = 4u;
    switch (shape.size()) {
        case 1: return ncnn::Mat(shape[0], elemsize);
        case 2: return ncnn::Mat(shape[1], shape[0], elemsize);
        case 3: return ncnn::Mat(shape[2], shape[1], shape[0], elemsize);
        case 4: return ncnn::Mat(shape[3], shape[2], shape[1], shape[0], elemsize);
        default: return ncnn::Mat();
    }
}

std::vector<int> shapeOf(const ncnn::Mat& mat) {
    switch (mat.dims) {
        case 1: return {mat.w};
        case 2: return {mat.h, mat.w};
        case 3: return {mat.c, mat.h, mat.w};
        case 4: return {mat.c, mat.d, mat.h, mat.w};
        default: return {};
    }
}

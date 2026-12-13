#pragma once

#include <mat.h>

#include <vector>

// Shapes run outermost first, as in PyTorch: [c, h, w] is ncnn's Mat(w, h, c).
ncnn::Mat createMat(const std::vector<int>& shape);

std::vector<int> shapeOf(const ncnn::Mat& mat);

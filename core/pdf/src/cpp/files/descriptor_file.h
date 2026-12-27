#pragma once

#include <fpdfview.h>

/** A file PDFium reads through its descriptor, as Android opens files the app has no path to. */
class DescriptorFile {
public:
    /** Reads through a copy of [descriptor], which the caller may close; null when it can't be read at any place. */
    static DescriptorFile* open(int descriptor);

    ~DescriptorFile();

    DescriptorFile(const DescriptorFile&) = delete;
    DescriptorFile& operator=(const DescriptorFile&) = delete;

    /** What PDFium reads the file by, valid as long as this object. */
    FPDF_FILEACCESS access;

private:
    DescriptorFile(int descriptor, unsigned long length);

    const int descriptor;
};

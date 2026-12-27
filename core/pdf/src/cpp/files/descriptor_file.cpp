#include "files/descriptor_file.h"

#include <cerrno>
#include <climits>
#include <sys/stat.h>
#include <unistd.h>

static int readBlock(void* file, unsigned long position, unsigned char* buffer, unsigned long size) {
    int descriptor = *static_cast<const int*>(file);
    unsigned long done = 0;
    while (done < size) {
        ssize_t count = pread64(descriptor, buffer + done, size - done, static_cast<off64_t>(position) + done);
        if (count < 0 && errno == EINTR) continue;
        if (count <= 0) return 0;
        done += static_cast<unsigned long>(count);
    }
    return 1;
}

DescriptorFile::DescriptorFile(int descriptor, unsigned long length) : access(), descriptor(descriptor) {
    access.m_FileLen = length;
    access.m_GetBlock = readBlock;
    access.m_Param = const_cast<int*>(&this->descriptor);
}

DescriptorFile::~DescriptorFile() {
    close(descriptor);
}

DescriptorFile* DescriptorFile::open(int descriptor) {
    struct stat64 status = {};
    if (fstat64(descriptor, &status) != 0 || !S_ISREG(status.st_mode)) return nullptr;
    if (static_cast<uint64_t>(status.st_size) > ULONG_MAX) return nullptr;
    int copy = dup(descriptor);
    return copy < 0 ? nullptr : new DescriptorFile(copy, static_cast<unsigned long>(status.st_size));
}

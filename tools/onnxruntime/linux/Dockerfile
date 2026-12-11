# The system build.sh builds the Linux library in: AlmaLinux 8 (manylinux_2_28), where Microsoft builds its own Linux
# packages of ONNX Runtime. Its glibc 2.28 and libstdc++ (GLIBCXX 3.4.25) are the floor the library then needs, the
# same glibc floor as the desktop app's libarchive and libmpv; gcc-toolset-14 links newer C++ runtime parts statically.
FROM quay.io/pypa/manylinux_2_28_x86_64@sha256:0f9ea13290d1f6b5c77cffbade29e127b0b1905a240afa4d79a18f5276c1a08d

RUN dnf install -y java-17-openjdk-devel && dnf clean all
RUN /opt/python/cp312-cp312/bin/pip install --no-cache-dir --disable-pip-version-check ninja==1.13.2 \
    flatbuffers==25.12.19

ENV PATH=/opt/python/cp312-cp312/bin:$PATH JAVA_HOME=/usr/lib/jvm/java-17-openjdk

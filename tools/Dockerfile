# Build environment for the tools in this directory and the steps in docs/guides/repacking.md.
#   docker build -t od9-tools tools/
#   docker run --rm -it --privileged -v "$PWD":/work -w /work od9-tools
# --privileged is only needed for the loop-mount route; sysedit.py works without it.
FROM debian:bookworm-slim

RUN apt-get update && apt-get install -y --no-install-recommends \
        adb apksigner attr brotli ca-certificates cpio curl e2fsprogs file \
        gzip mkbootimg openssl patch python3 python3-capstone signapk unzip xxd zip \
    && rm -rf /var/lib/apt/lists/*

ENV PATH="/opt/od9-tools/ota:/opt/od9-tools/re:/opt/od9-tools/unit:${PATH}"
COPY . /opt/od9-tools/

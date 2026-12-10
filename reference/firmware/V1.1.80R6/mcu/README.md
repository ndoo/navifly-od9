# MCU images for V1.1.80R6

The V1.1.80R6 package carries four MCU images. The package stores each one at `AutoUpdate/mcu/<family>/jacmcu.bin`, and the same file also sits at `vendor/data/mcu/<family>/jacmcu.bin` on the device. The images are not redistributed here, so this directory holds only this README. The table gives the size and SHA-256 of each image, so you can check the copy you extracted.

| family | size (bytes) | sha256 | notes |
|---|---|---|---|
| JCCM10 | 10256 | `d40a1187dd4b51c9652064cf29ef4530451d927c2d7ee4f79487052fc8b69f8b` | 8051 core |
| JCCM20 | 10256 | `10d2596444053a4a7e925cd5fb4ff695e17432cb682eb1e109d250f77e983941` | 8051 core |
| JCMM30 | 11152 | `296e363b9bf5456863dc1cd91003f9577d23a8e89c940b5c956f94bbeb66da86` | Cortex-M, app at 0x08001000; current OD9 units |
| JCST_8229E2_8T7 | 17808 | `b73c89af8ba9b417446b6c59101dec87c592f8a0fdb67c8d9e98a334a8210f95` | HK32C030C8T7 |

JCMM20 and JCMM30 boards are not interchangeable. Identify the MCU family on your board before you flash anything, and never flash another family's image.

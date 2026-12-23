# Overclock and undervolt: what others report

Research of 2026-12-23 on Reddit and the web, by two agents. No clock above the factory value and no voltage was written on the console. First-hand reports are not measures of ours.

## Decision

The owner decided on 2026-12-23: no overclock and no undervolt. The gain is below 2 %, and it needs a changed boot partition with no official image to go back to.

## Result

- No source shows an overclock of the CPU or the GPU on a Retroid Pocket 6.
- On other 8 Gen 2 devices that are not Galaxy phones, the GPU stops at about 692 MHz, 1.8 % over the 680 MHz of this console. Above it the system boots but runs at about 2 frames per second ([AYN Thor](https://www.reddit.com/comments/1u6t24s), [Xiaomi 13](https://xdaforums.com/t/undervolt-xiaomi-13-konabess.4669378/)). The cause is not proven.
- No CPU overclock was found for this chip. The driver reads the clocks from a hardware table that the firmware fills (`drivers/cpufreq/qcom-cpufreq-hw.c` of LineageOS/android_kernel_ayn_qcs8550).

## Why root is not enough

The GPU table comes from the device tree at the start of the driver (`adreno.c` and `adreno_gen7_rpmh.c` of LineageOS/android_kernel_qcom_sm8550-modules). The nodes under `/sys` only select a level of that table. A new clock or a lower voltage needs a changed `vendor_boot` partition.

## Risk of a changed `vendor_boot`

- This console reports `ro.boot.flash.locked=0` and the boot state `orange`, so the bootloader is unlocked.
- No official stock image is published. Owners get files from the support by email, and one unofficial copy circulates. The two public recovery repositories hold no usable data.
- A bad image stops at the logo. The reported recovery is EDL mode with a dump of the own device.
- No report shows hardware that an overclock destroyed.

## What owners gain from lower clocks

- One owner of this console reports almost half the power in one game with a CPU limit ([thread](https://www.reddit.com/comments/1u3qe4k)). Another reports about 20 degrees less in big games ([thread](https://www.reddit.com/comments/1urf7ue)).
- Measured on an AYN Thor, which has the same chip and other cooling: the GPU step from 550 to 680 MHz gives 24 % more clock for 42 % more power ([lucker6/ayn-thor-gki](https://github.com/lucker6/ayn-thor-gki), `device/baseline/FINDINGS.md`).
- An undervolt of the GPU is reported on phones with this chip, with no measured saving. It has the same risk as an overclock, because it changes `vendor_boot` too.

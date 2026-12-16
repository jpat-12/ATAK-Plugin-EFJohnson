# EF Johnson 5112 ATAK Plugin

A planned ATAK-CIV plugin that sends and receives Cursor on Target (CoT) data, such as
position (PLI), chat and map points, over VHF P25 using an EF Johnson 5112 portable radio
as a packet data modem. There is no cloud service and no subscription: the plugin talks to
the radio over a wired serial link, and the radio carries the data over the air.

_________________________________________________________________
## PURPOSE AND CAPABILITIES

Planned capabilities, from [`FEASIBILITY_REPORT.md`](FEASIBILITY_REPORT.md):

- Listen to ATAK's CoT events, queue them by priority (PLI > chat > map data) and send them
  through the radio's P25 Packet Data mode.
- Receive CoT from other 5112 radios on the same channel and inject it into ATAK.
- Use whatever channel the operator selects on the radio's channel knob. The plugin does
  not change channels.
- Status UI showing connection state and packet counts. Configurable update rates (PLI
  every 30 s by default on a shared channel).

The channel is single-hop broadcast: every radio on the same frequency and NAC hears every
other one. It is not a routed multi-hop mesh.

_________________________________________________________________
## STATUS

**Not yet built.** Pre-development research only; there is no code. The go/no-go summary
and the first integration path to try are in [`docs/DECISION.md`](docs/DECISION.md).

Two things must be confirmed before any code is written:

1. The radio has the **P25 conventional data** factory option. Check it with PCConfigure
   (Transfer → Read Options From Radio).
2. The byte-level framing used on the radio's RS-232 port in data mode. The operating
   manual does not document it.

_________________________________________________________________
## PORTS REQUIRED

This plugin uses no IP ports. Everything goes through the serial link to the radio and
then over the air.

| Link | Interface | Settings (from the report) |
|---|---|---|
| Tablet ↔ USB-serial adapter | USB OTG (Android USB host mode) | No root required |
| USB-serial adapter ↔ radio | RS-232, DB9, via the radio's side accessory connector | 9600 8N1 assumed. The serial rate in data mode is **not confirmed** (9600 or 19200 likely) |
| Radio ↔ radio | VHF P25 conventional, packet data | 9600 bps over the air; same frequency and NAC on all radios |

Android permission: USB host access (`android.hardware.usb`).

_________________________________________________________________
## EQUIPMENT REQUIRED

Per station (two stations for any over-the-air test):

- **EF Johnson 5112** (VHF 5100 series) with factory options **P25 conventional
  operation** and **P25 conventional data**, programmed with at least one P25
  conventional channel with data enabled and a P25 Packet Data option button.
- **EFJ programming cable 023-5100-970** (USB) or **023-5100-920** (serial). Either one
  presents a female DB9 RS-232 connector to the external device.
- **USB-serial adapter with an FTDI FT232R chip.** The report advises avoiding CH340.
- **USB OTG adapter** for the tablet's USB-C or Micro-USB port.
- **Android tablet or phone** that supports USB OTG host mode and runs ATAK-CIV.

For radio setup:

- A Windows PC with **PCConfigure** to read the radio's options and program the data
  channel.

_________________________________________________________________
## EQUIPMENT SUPPORTED

- Radio: EF Johnson 5112 (5100 series, VHF). Other 5100 portables with the P25 Packet Data
  option may work but have not been examined.
- Serial adapters supported by `usb-serial-for-android` (FTDI, Prolific PL2303, Silabs
  CP210x, CH340). FTDI FT232R is recommended.

_________________________________________________________________
## COMPILATION

**Not yet built.** There is no Gradle project yet. When development starts, the plugin
will be scaffolded from the TAK development template's ATAK starter and built against the
ATAK-CIV SDK from tak.gov, which is never committed to this repository.

_________________________________________________________________
## DOCUMENTS

| File | Contents |
|---|---|
| [`docs/DECISION.md`](docs/DECISION.md) | Go/no-go options and the first integration path to try |
| [`FEASIBILITY_REPORT.md`](FEASIBILITY_REPORT.md) | Full feasibility research (hardware, data mode, plugin design, risks) |

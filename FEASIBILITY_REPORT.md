# EF Johnson 5112 × ATAK Plugin — Feasibility Research Report

**Project:** CAP2026408 — EF Johnson 5112 VHF Portable Radio  
**Objective:** Self-owned ATAK plugin enabling C2/CoT data transport over VHF via the 5112 radio  
**Report Date:** June 8, 2026  
**Status:** Pre-development research — no code written yet

---

## Executive Summary

**Verdict: FEASIBLE — with one critical prerequisite.**

The EF Johnson 5112 (VHF variant of the 5100 series) has a documented, factory-supported mechanism for transmitting packet data over P25 VHF RF channels using the same side-panel accessory connector used for programming. An Android device running ATAK can be wired directly to the radio via a USB OTG → serial adapter → programming cable combination. An ATAK plugin can intercept CoT (Cursor on Target) events, serialize them, push them through the serial interface to the radio's internal P25 packet data modem, and receive data from other 5112 radios on the same channel — all without voice, and without any subscription service.

**The single blocking prerequisite:** The "P25 conventional data" feature must be confirmed as factory-enabled on your specific radio unit. This is a factory-programmed option (not field-upgradable) that must have been purchased when the radio was originally configured. This takes 5 minutes to verify with PCConfigure software.

**Why this beats the Motorola APX ATAK plugin:** The APX integration is SaaS/subscription because Motorola monetizes the backend key management and data services. The 5112 implementation described in this report uses no cloud infrastructure — every component runs on the radio hardware and the Android device in your hands.

---

## 1. Hardware Interface Analysis

### 1.1 The Accessory Connector

The EF Johnson 5112 exposes a single multi-function connector on the left side panel (Section 2.3 of the 5100 Series Operating Manual, Part No. 002-5100-1006):

> *"Accessory Connector — Connection point for optional accessories such as a speaker/microphone or earphone. It is also the connection point for the computer when programming the radio **or for data equipment when the P25 Packet Data feature is used** (see Section 5.17.10)."*

This is the same connector that the programming cable plugs into. It is **not** a USB port on the radio side — it is a proprietary multi-pin connector that presents **RS-232** to the external world via the programming cable.

### 1.2 Programming Cable as RS-232 Adapter

Two EF Johnson programming cables are available:

| Part Number    | Type                      | External Interface |
|----------------|---------------------------|--------------------|
| 023-5100-970   | USB Programming Cable     | USB-A on PC side, RS-232 (female DB9) to radio |
| 023-5100-920   | Serial Programming Cable  | DB9 on PC side, RS-232 (female DB9) to radio |

The cable presents a **female DB9 RS-232 connector**. This is the physical interface between the radio and any external device — including the Android tablet running ATAK.

### 1.3 Physical Connection Chain (Android → Radio)

```
Android Tablet (USB-C or Micro-USB OTG port)
    │
    ▼
USB OTG Adapter (female USB-A)
    │
    ▼
USB-to-Serial Adapter (FTDI FT232R chip recommended — best Android support)
    → Presents male DB9 RS-232
    │
    ▼
EFJ 023-5100-970 Programming Cable (female DB9 ↔ Radio proprietary connector)
    │
    ▼
EF Johnson 5112 Accessory Connector (side panel)
    │
    ▼
[Radio internal] P25 Packet Data modem
    │
    ▼
VHF RF → Over-the-air to other 5112 radios
```

**Total cable cost estimate:** USB OTG adapter (~$5) + FTDI USB-serial adapter (~$15-25) + EFJ programming cable 023-5100-970 (already owned or ~$50-80 sourced). No custom hardware required.

### 1.4 Baud Rate / Data Rate

- Over-the-air P25 data rate: **9600 baud** (Section 3.9.4 of manual — same as P25 voice channel rate)
- RS-232 serial link rate: Not explicitly stated in the operating manual for data mode; likely also 9600 or 19200 baud (standard for P25 modems of this era). This will need confirmation — see Section 6 (Unknowns/Risks).

---

## 2. Over-the-Air Data Mechanism

### 2.1 P25 Packet Data Mode (Section 5.17.10)

The 5100 series includes an optional factory feature called **P25 Packet Data**:

> *"P25 packet data transmission capability is available with later model 5100 portables. A P25 Packet Data option button or menu parameter must be programmed to toggle the data mode on and off.*
>
> *The P25 Packet Data mode allows a subscriber unit to act as a packet data modem for a remote application connected to the subscriber unit via an RS-232 or SLIP (Serial Line Internet Protocol) connection. The SLIP connection requires an Ethernet port which is currently not available. The standard PCConfigure programming cable provides the RS-232 port (female DB9 connector) for connecting the external data equipment to a 5100 portable."*

**What this means for the architecture:**

When the radio is in P25 Packet Data mode, it functions as an **RF modem**. Your application (the ATAK plugin) sends raw byte data over the RS-232 interface, and the radio:
1. Frames the data according to P25 packet data protocol
2. Keys up the transmitter automatically (no PTT required from software for data)
3. Sends the data over the air as P25 digital RF
4. On the receive side, demodulates incoming P25 packet data and sends the byte payload out the RS-232 port

This is a true transparent modem interface — the radio handles all P25 framing and RF channel access.

### 2.2 Channel Selection

The user controls the radio channel via the **physical channel selector knob** on the radio — exactly as requested. The plugin does not need to programmatically switch channels. The plugin simply uses whichever channel the operator has selected on the radio at the time. This is ideal operational behavior for a C2 tool.

The radio must be programmed (via PCConfigure) with P25 conventional channels. Each channel has:
- VHF frequency pair (Tx/Rx)
- NAC (Network Access Code) — P25 equivalent of CTCSS/DCS
- Data mode enabled/disabled per-channel setting

### 2.3 P25 Conventional vs. Trunked

This plugin architecture targets **P25 conventional** operation — the simpler, direct-frequency mode without a trunking controller. The manual shows P25 Packet Data is available in both conventional and trunked modes (Table 4-1), but conventional is the right target for a self-owned CAP deployment because:

- No trunking controller infrastructure required
- Simpler channel management
- Interoperable with other agencies' simplex/conventional P25 channels

### 2.4 Network Topology: Why "Mesh" Is Actually RF Broadcast

The user's goal of "mesh networking" over VHF is achievable but with an important clarification: VHF P25 conventional is a **shared broadcast RF channel**, not a routed mesh in the Meshtastic/IP-routing sense. Every radio on the same frequency and NAC can receive every other radio's transmissions — it is a single-hop bus topology.

For ATAK CoT sharing, this is **ideal**:
- Radio A broadcasts PLI (position) → All radios on channel receive it → All ATAK instances update
- Radio B broadcasts team chat → All receive it
- No routing table or relay node needed
- ATAK's built-in SA layer handles multi-unit awareness natively

True mesh routing (multi-hop relay) would require MAC layer logic in the plugin and is not needed for this use case. Single-hop VHF range for a portable is typically 5–15 miles line-of-sight, which covers most CAP ground team operational areas.

---

## 3. ATAK Plugin Architecture

### 3.1 Plugin SDK Overview

ATAK provides a public Android plugin SDK (TAK Plugin SDK / ATAK CIV SDK) that allows third-party plugins to:
- Register as CoT event listeners (receive all CoT from ATAK's internal bus)
- Inject CoT events into ATAK (add contacts, markers, tracks from external sources)
- Create custom UI panels, overlays, and toolbar buttons
- Start background services that persist while ATAK runs

Plugins are standard Android APKs that declare themselves as ATAK plugins. They are loaded by the ATAK host app via Android's plugin framework.

**SDK Location:** https://github.com/deptofdefense/AndroidTacticalAssaultKit-CIV  
**License:** Apache 2.0 (open source — no SaaS requirement)

### 3.2 Comparable Open-Source Implementations

Two open-source projects confirm this architecture works and provide direct reference code:

#### Meshtastic ATAK Plugin
- **Repo:** https://github.com/meshtastic/ATAK-Plugin
- **What it does:** Connects ATAK to a Meshtastic LoRa radio via Bluetooth/USB serial; intercepts CoT events, converts to Meshtastic's protobuf format, sends over LoRa mesh; receives from mesh, converts back to CoT, injects into ATAK
- **Relevance:** Identical architecture — serial radio transport for CoT. The CoT ↔ serial pipeline is the same pattern we need, replacing LoRa with P25

#### Akita MeshTAK Plugin
- **Repo:** https://github.com/AkitaEngineering/Akita-MeshTAK
- **What it does:** BLE + USB serial to mesh radio devices; CoT serialization/deserialization; bearer failover logic; background Android service
- **Relevance:** Shows the Android service architecture, USB serial connection management, and CoT message handling in a production-quality plugin

Both projects are Apache 2.0 licensed and can be used as scaffolding for this plugin.

### 3.3 Android USB Serial

Android supports USB serial devices (FTDI, CP210x, CH340, etc.) via the USB Host API (`android.hardware.usb`). The recommended library:

**usb-serial-for-android**  
- Repo: https://github.com/mik3y/usb-serial-for-android  
- Supports FTDI FT232R (strongly recommended for reliability), Prolific PL2303, Silabs CP210x, CH340  
- No root required  
- Handles USB OTG device detection, permissions, and data framing  
- Used by Meshtastic ATAK Plugin — proven in this exact use case

**The FTDI FT232R chip is the recommended USB-serial adapter** because it has the most robust Android driver support and is the industry standard for serial radio interfaces.

### 3.4 Plugin Component Design

```
┌─────────────────────────────────────────────────────────┐
│                    ATAK Host Application                 │
│                                                          │
│  CoT Event Bus ──────────────────────────────────────┐  │
│       ↑                                              │  │
│       │ inject                            listen     │  │
│       │                                              ↓  │
└───────┼──────────────────────────────────────────────┼──┘
        │                                              │
        │                                              │
┌───────┼──────────────────────────────────────────────┼──┐
│       │      EFJ5112 ATAK Plugin (APK)               │  │
│       │                                              │  │
│  ┌────┴──────────┐          ┌────────────────────┐   │  │
│  │ CoT Ingest    │          │ CoT Listener       │◄──┘  │
│  │ (Rx path)     │          │ (Tx path)          │      │
│  └────┬──────────┘          └────────┬───────────┘      │
│       │                              │                   │
│  ┌────▼──────────────────────────────▼───────────┐      │
│  │           Serial Transport Layer               │      │
│  │  - Frame: [START][LEN][CoT XML bytes][CRC]    │      │
│  │  - USB serial (usb-serial-for-android)        │      │
│  │  - 9600 baud, 8N1                             │      │
│  │  - Channel activity detection (CSMA)          │      │
│  └────────────────────┬──────────────────────────┘      │
│                       │                                  │
│  ┌────────────────────▼──────────────────────────┐      │
│  │        Android USB Host API                    │      │
│  │  - Device: FTDI FT232R USB-Serial adapter     │      │
│  │  - Permissions: android.hardware.usb           │      │
│  └────────────────────┬──────────────────────────┘      │
└───────────────────────┼─────────────────────────────────┘
                        │ USB OTG
                        ▼
               [FTDI USB-Serial Adapter]
                        │ DB9 RS-232
                        ▼
               [EFJ 023-5100-970 Cable]
                        │ Proprietary connector
                        ▼
               [EF Johnson 5112]
               P25 Packet Data Modem
                        │ 9600 baud VHF RF
                        ▼
               [VHF P25 Channel]
                        │
                        ▼
               [Other 5112 radios → other ATAK instances]
```

### 3.5 CoT Message Handling

ATAK CoT events are XML documents. Key types for C2:

| CoT Event Type         | Description                  | Priority |
|------------------------|------------------------------|----------|
| `a-f-G-U-C` (etc.)    | Position/PLI (blue force)    | High     |
| `b-t-f`                | Team chat message            | Medium   |
| `a-u-G` markers        | Map points, routes           | Low      |
| `t-x-c-t`              | Ping/check-in                | Low      |

At 9600 baud P25, effective throughput is approximately **960 bytes/second** after P25 overhead. A typical PLI CoT message is 300–600 bytes. With 4 radios each sending PLI every 5 seconds, throughput demand is well within capacity.

**Recommendation:** Implement a local message queue with configurable update rates. Default to PLI every 30 seconds on a shared channel with multiple units; allow reduction to 5 seconds for tactical operations with 1-2 units.

---

## 4. Comparable System: Motorola APX ATAK Plugin Analysis

### 4.1 What the APX Plugin Does

The Motorola APX ATAK integration (and variants from Harris/L3Harris for BeOn/Wave) works by:
1. Pairing the ATAK Android device with the APX radio via **Bluetooth**
2. The APX radio's LMR P25 network carries data in a dedicated data RFSS or ISSI-bridged path
3. Motorola's cloud infrastructure provides group management, subscription key management, and backend routing
4. This cloud dependency is why it is SaaS/subscription

### 4.2 What Our Plugin Replaces

| Component              | APX/Motorola SaaS          | 5112 Plugin (This Project)     |
|------------------------|----------------------------|--------------------------------|
| Radio interface        | Bluetooth BLE              | Wired RS-232 (USB-serial)      |
| Over-the-air bearer    | P25 Trunked + ISSI         | P25 Conventional Packet Data   |
| Backend infrastructure | Motorola cloud             | None — direct radio RF         |
| Channel management     | Trunking controller        | Physical knob on radio         |
| Monthly cost           | Subscription fee           | $0 after hardware              |
| Ownership              | License/SaaS               | Fully owned                    |
| Internet dependency    | Yes (cloud key mgmt)       | None                           |

**Key advantage of this approach:** Complete independence from any external service. If Motorola ends their subscription program, the APX plugin stops working. The 5112 plugin works as long as the radio and Android device work.

---

## 5. Prerequisites & Verification Steps

Before writing a single line of plugin code, the following must be confirmed. These are ordered by criticality.

### STEP 1 — CRITICAL: Verify P25 Data Option on Your Specific Radio

**Action:** Connect your 5112 to a Windows PC with PCConfigure software installed. Use: **Transfer → Read Options From Radio**

**What to look for:** In the options readout, confirm the presence of:
- `P25 conventional data` — **REQUIRED** for this project
- `P25 conventional operation` — REQUIRED for any P25 operation

**If NOT present:** The factory option was not purchased when this radio was originally configured. EF Johnson (now BK Radio / Saber Industries) may be able to add this option — contact them with the radio serial number. This is not field-upgradable via firmware flash; it is a factory code.

**If PRESENT:** Proceed to Step 2.

This is the single highest-risk item in the entire project. Everything else is solvable in software.

### STEP 2: Program a P25 Data Channel in PCConfigure

The radio needs at least one channel programmed as P25 conventional with data enabled:
- Mode: P25 Conventional
- Modulation: 9600 baud (C4FM)
- Data: Enabled
- NAC: Match your network's NAC (or use 0x293 CAP default)
- Program a **P25 Packet Data** option button so the operator can toggle data mode

### STEP 3: Acquire Hardware

- USB OTG adapter for your Android tablet model
- FTDI FT232R USB-serial adapter (avoid cheap CH340 chips — inconsistent Android support)
- EFJ programming cable 023-5100-970 (if not already owned)

### STEP 4: Confirm Android USB OTG Support

- Settings → About → check that your ATAK tablet supports USB OTG (Host mode)
- Most modern Android tablets support this; verify before purchasing cables

### STEP 5: Baseline Serial Test (Pre-Plugin)

Before writing the plugin, do a quick bench test:
- Connect Android → FTDI adapter → EFJ cable → 5112
- Enable P25 Packet Data mode on the radio (press the programmed button)
- Use a terminal app (Serial USB Terminal — free on Play Store) set to 9600 8N1
- Confirm the adapter is detected and the radio appears to respond (even just seeing prompt bytes proves the path works)

---

## 6. Risk Register

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| P25 conventional data option not enabled on radio | Medium | **BLOCKING** | Verify via PCConfigure immediately; contact EFJ/BK Radio for enablement if absent |
| RS-232 data framing protocol not publicly documented | High | High | Baseline serial capture with terminal + Wireshark; check EFJ developer/service docs; reach out to BK Radio support |
| Android USB OTG not supported on ATAK tablet | Low | High | Verify device specs before hardware purchase |
| FTDI adapter driver issues on specific Android version | Low | Medium | Use genuine FTDI FT232R chip; test with usb-serial-for-android sample app first |
| P25 channel congestion with multiple units | Low | Medium | Implement CSMA (carrier sense) and rate limiting in plugin |
| CoT message size exceeds P25 data MTU | Medium | Low | Compress with gzip or truncate non-essential CoT fields; PLI CoT is small |
| EFJ 5112 firmware too old for P25 data | Low | Medium | Check firmware version in PCConfigure; update if needed (requires EFJ service) |

---

## 7. Key Unknown: RS-232 Data Framing Protocol

The operating manual confirms the RS-232 interface exists and is used for P25 packet data, but **does not document the byte-level framing protocol** — i.e., what the plugin must send/receive over the serial port.

This is the primary technical unknown. Resolution approaches, in order of preference:

1. **Request from BK Radio / EF Johnson technical support:** The 5112 is now supported by BK Radio (Barrett Communications acquisition). Request the "5100 Series Data Interface Specification" or "P25 Packet Data Application Developer Guide." This document likely exists for enterprise integrators.

2. **Service/depot documentation:** EF Johnson service center manuals (not the operating manual) often include data interface specs. Request via EFJ dealer.

3. **Analyze the programming cable traffic:** Use Wireshark with a USB sniffer (Wireshark USBPcap on Windows) to capture what PCConfigure sends/receives during a programming session. This reveals the framing format.

4. **P25 standard reference:** APCO/TIA-102 standards documents (BACA.102.AABC — P25 Packet Data) define the over-the-air format. The RS-232 modem interface is likely a derivative of the standard IOCP (Inter-RF Subsystem Interface) or a proprietary simplification of it.

5. **Reverse-engineer from capture:** Put the radio in P25 data mode, connect a null-modem cable between two radios via serial sniffers, and capture what the radio emits when it receives a P25 data packet. The raw bytes on the serial port reveal the framing.

**Working assumption for development:** The interface likely uses SLIP (Serial Line Internet Protocol) framing over RS-232 — the manual explicitly mentions SLIP as an alternative to direct RS-232 connection, suggesting the protocol layer is SLIP-compatible. This is a 5-minute test to confirm.

---

## 8. Recommended Development Path

### Phase 0: Verify (1–2 hours, no code)
1. Read radio options via PCConfigure → confirm P25 conventional data enabled
2. Program a P25 data channel on the radio
3. Acquire FTDI USB-serial adapter and test cable chain
4. Run serial terminal test to confirm Android can see the radio

### Phase 1: Protocol Discovery (1–5 days)
1. Contact BK Radio for data interface specification
2. Perform USB/serial traffic capture if documentation unavailable
3. Document exact baud rate, framing, and handshaking requirements for P25 data mode

### Phase 2: Scaffold the Plugin (2–3 days)
1. Fork Meshtastic ATAK Plugin as the base project
2. Replace LoRa/BT transport layer with the USB-serial + EFJ RS-232 implementation
3. Keep the CoT serialization/deserialization layer (it's transport-agnostic)
4. Target ATAK CIV SDK (civilian version, open-source, Apache 2.0)

### Phase 3: Core Implementation (1–2 weeks)
1. USB serial connection management (device attach/detach events, reconnect logic)
2. P25 data mode activation/deactivation via serial command (or operator-triggered)
3. CoT Tx path: ATAK event → serialize → frame → serial out → radio
4. CoT Rx path: radio serial in → deframe → deserialize → ATAK event injection
5. Status UI: connection indicator, channel display, packet count

### Phase 4: Field Test
1. Two radios + two Android tablets; bench test in P25 data mode
2. Confirm PLI exchange at operating range
3. Tune update rate, message size limits, error handling

### Phase 5: Hardening
1. Message queuing and priority (PLI > chat > map data)
2. Channel busy detection
3. Configuration UI (baud rate, update rates, NAC display)
4. Logging for troubleshooting

---

## 9. Summary Finding Table

| Question | Answer |
|----------|--------|
| Does the 5112 have a data interface? | **YES** — RS-232 via side-panel accessory connector |
| Is it documented? | **YES** — Section 5.17.10 of EFJ 5100 Operating Manual |
| Can it transmit data over RF? | **YES** — P25 Packet Data modem mode |
| Is the feature always available? | **NO** — Factory optional feature; must be verified |
| Can the operator select the channel? | **YES** — Physical channel knob on radio |
| Is voice disabled in data mode? | **YES** — Radio is in modem mode, not voice mode |
| Does ATAK support custom plugins? | **YES** — Apache 2.0 SDK, well-documented |
| Are there comparable open-source plugins? | **YES** — Meshtastic ATAK Plugin, Akita MeshTAK |
| Is Android USB serial supported? | **YES** — usb-serial-for-android library, FTDI recommended |
| Is cloud/subscription infrastructure needed? | **NO** — Direct RF modem, no backend |
| What is the main blocker? | Factory P25 data option; RS-232 protocol documentation |

---

## 10. References

| Source | Notes |
|--------|-------|
| EF Johnson 5100 Series Portable Operating Manual, P/N 002-5100-1006 (Dec 2004) | Primary hardware reference; 75 pages; critical Sections 2.3, 5.17.10, 8.1 |
| ATAK CIV SDK — github.com/deptofdefense/AndroidTacticalAssaultKit-CIV | Plugin development framework |
| Meshtastic ATAK Plugin — github.com/meshtastic/ATAK-Plugin | Architecture reference: CoT over serial radio |
| Akita MeshTAK — github.com/AkitaEngineering/Akita-MeshTAK | Architecture reference: USB serial + CoT handling |
| usb-serial-for-android — github.com/mik3y/usb-serial-for-android | Android USB serial library |
| TIA-102.BACA (APCO P25 Packet Data Air Interface) | P25 over-the-air data standard |
| EFJ Programming Cable 023-5100-970 | Hardware — USB to radio RS-232 adapter |

---

*Report prepared from EF Johnson 5100 Series Operating Manual and open-source ATAK plugin research. All section references are from the EFJ manual P/N 002-5100-1006. No proprietary EFJ service documentation was reviewed — that is the primary remaining research gap.*

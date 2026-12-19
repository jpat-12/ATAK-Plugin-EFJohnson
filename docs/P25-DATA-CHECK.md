# Does the 5112 support P25 conventional data?

Desk research, 2026-12-18, done without a radio in hand. Short answer: **the 5100
family supports it, but only as an option, and nothing public says whether
Civil Air Patrol's radios were ordered with it.** Check each radio before relying
on it.

## What the sources say

- **5100 ES Models II/III operating manual (March 2008)**, filed online under
  model number 242-5112. Section 5.14.10, "P25 Packet Data": "P25 packet data
  transmission capability is available with model 5100 ES portables. A P25 Packet
  Data option button or menu parameter must be programmed to toggle the data mode
  on and off." It acts "as a packet data modem for a remote application connected
  ... through an RS-232 or ... SLIP connection", and the standard PCConfigure
  programming cable provides the RS-232 port (female DB9). Table 4.1 lists
  "P25 Packet Data" as a programmable option.
  [manualmachine.com copy](https://manualmachine.com/efjohnson/2425112/11376352-users-manual)
- **5100 Series operating manual (Dec 2004)**, the feasibility report's source,
  says the same with "later model 5100 portables" instead of "5100 ES". So older
  5112s may not have it at all.
- **CAP purchase.** CAP's 2006 EFJ order ($4.4 million, P25 radios and accessories)
  was announced publicly, but no public source lists which factory options were
  ordered. [RadioReference thread quoting the release](https://forums.radioreference.com/threads/civil-air-patrol-going-with-project-25-radios.47819/)
- **CAP is retiring them.** CAP's new ground team kits carry Motorola APX 4000s,
  replacing EFJ portables that CAP used for 10 to 14 years and that EFJ no longer
  supports. [CAP News](https://www.cap.news/new-ground-team-radio-kits-are-ready)

## What this means

1. Every CAP-issued 5112 is P25 capable for voice. P25 **data** is a separate
   factory option and is unconfirmed for any particular unit.
2. The check is still PCConfigure, Transfer, Read Options From Radio, looking for
   "P25 conventional data" (report section 5, Step 1). A 5100 ES (Model II/III)
   is more likely to have the feature than an early 5100.
3. EFJ's end of support for CAP's radios makes the vendor route for the serial
   data format (report section 7, option 1) less likely to work. Plan on capturing
   the format from a radio instead.
4. As CAP retires these radios, surplus units may be easier to get for bench
   testing. Read the options of any unit before buying it.

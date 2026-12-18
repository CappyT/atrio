# Spec Delta

## Purpose

The home screen no longer sends the Device button to a vendor screen. The `device-panel` capability defines what the Device button opens.

## REMOVED Requirements

### Requirement: Device button before phase 2
**Reason**: The Hub has its own Device Panel, so the Device button no longer opens the vendor Handheld Settings.
**Migration**: The Device button opens the Device Panel, as the `device-panel` capability says. The vendor screens that still hold a function stay reachable from rows of the Device Page.

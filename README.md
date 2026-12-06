# MiddleKeyPing

MiddleKeyPing is a client-only Fabric mod for Minecraft 1.20.1. Press the ping binding while pointing at a block, entity, or dropped item within 128 blocks to share a marker with clients running the mod.

## Controls

The default ping binding is middle mouse button press. Press H to hide or show all ping markers; both bindings can be changed under Options > Controls > Key Binds > MiddleKeyPing. The ping binding listens for a button press, not mouse-wheel scrolling.

## Markers

Markers use a stable color derived from the sender's UUID and show the sender and your distance to the target. Block markers stay at the hit position and appear at the screen edge when outside your view. Entity markers follow and outline the entity on the client; they clear when that entity unloads. Each sender's newest marker replaces their previous one. Markers from other dimensions are hidden until you return to that dimension. A sender's marker clears when they leave the server, and all markers clear when your client disconnects.

The marker code travels as an ordinary public chat message. This version sends an `MKP2` envelope with the sender identity so modded clients can still attribute markers when a server forwards formatted, unsigned, or system chat. It also accepts legacy `MKP1` markers when the chat event provides the sender. Players without this version of the mod may see the code, and servers that suppress, alter, or do not broadcast it cannot relay markers.

# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2024

### Added
- **Black Hole Wand** - Summon a devastating black hole
  - Press K to receive the wand
  - Right-click to cast up to 50 blocks away
  - Blocks get ripped out and orbit around the black hole in a vortex
  - Entities get sucked in (caster is immune)
  - After 5 seconds of suction, the black hole collapses dramatically
  - Massive explosion creates a 16-block radius crater
  - Drops the Nuclear Strike Designator on explosion

- **Nuclear Strike Designator** - Call in a nuclear missile strike
  - Dropped by the Black Hole explosion
  - Equip to see a red laser pointer showing your target
  - Right-click to call in a missile strike (up to 100 blocks range)
  - Countdown appears on screen: 5... 4... 3... 2... 1... IMPACT!
  - Custom 3D missile model with smoke trail
  - Mushroom cloud explosion with 25-block radius crater
  - Caster takes reduced damage from their own strikes

### Features
- Beautiful particle effects for both weapons
- Custom entity renderers
- Cinematic sound design
- Owner immunity system (your weapons won't kill you)
- 10-second cooldown on Black Hole Wand
- 30-second cooldown on Nuclear Strike Designator

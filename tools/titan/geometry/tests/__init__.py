"""Unit tests of the shared geometry gate (stdlib unittest; driven by tools/titan/geometry.test.mjs).

Two groups: stdlib-only modules (test_protocol, test_captures, test_residual_stdlib) run wherever python3 exists,
CI included; pixel modules (test_engine, test_frozen_parity) need PIL + numpy and skip on CI through the driver.
Run one case:  cd tools/titan/geometry && python3 -B -m unittest tests.test_protocol.FindLine.test_offsets
"""

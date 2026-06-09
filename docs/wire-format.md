# Wire Format

Network transport is not wired into the runtime path yet, but the binary frame format is
implemented in `chubby-wire` and tested with golden bytes.

```text
0                   4      5              13             17
+-------------------+------+---------------+--------------+-----------------+
| frameLength:int32 | type | requestId:i64  | flags:int32  | payload bytes   |
+-------------------+------+---------------+--------------+-----------------+
```

All integers are big-endian. Strings are a signed 16-bit byte length followed by UTF-8 bytes.
Byte arrays are a signed 32-bit byte length followed by raw bytes. UUID-like IDs are two
64-bit words, high bits first.

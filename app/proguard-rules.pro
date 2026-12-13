# SPDX-License-Identifier: GPL-3.0-or-later
# R8 rules for release (P6-01a). Libraries ship their own consumer rules (Room, Hilt, Media3,
# Navigation, kotlinx.serialization); these cover what they do not.

# Compile-time annotations MediaPipe's builders reference; never present at run time.
-dontwarn com.google.auto.value.**

# PdfBox's optional JPEG 2000 decoder (a separate library Readlark does not ship): JPX images
# simply fail to decode, as pdfbox-android documents.
-dontwarn com.gemalto.jp2.**

# MediaPipe's native code finds Java classes, fields and methods by name over JNI, and its options
# travel as protobuf-lite messages read by field name. Keep both whole.
-keep class com.google.mediapipe.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# MediaPipe's usage logging (RemoteLoggingClient) is built on Google's datatransport, which P5-01
# excludes from every configuration (telemetry, CLAUDE.md 3 and 4); debug builds run without it too.
-dontwarn com.google.android.datatransport.**
# The graph profiler's and graph templates' protos, not shipped in the tasks-audio AAR and never called by TTS.
-dontwarn com.google.mediapipe.proto.CalculatorProfileProto**
-dontwarn com.google.mediapipe.proto.GraphTemplateProto**

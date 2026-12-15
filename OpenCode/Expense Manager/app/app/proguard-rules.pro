# Default R8 rules. Nothing custom yet.

# pdfbox-android references the optional JP2 decoder, which is not bundled.
# R8 only needs the reference to be acknowledged for the obfuscated release build.
-dontwarn com.gemalto.jp2.JP2Decoder

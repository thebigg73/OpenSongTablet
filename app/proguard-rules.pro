# Stack traces for release crash reporting
-keepattributes SourceFile,LineNumberTable,Signature
-renamesourcefileattribute SourceFile

# Don't obfuscate code (makes it easier to read user crashes)
-dontobfuscate

# Keep Gson / Retrofit DTO classes, constructors, and fields (even with -dontobfuscate)
-keepclassmembers class com.garethevans.church.opensongtablet.openchords.** {
    <init>();
    <fields>;
}

# Keep Retrofit service interface methods and parameter/return types
-keep interface com.garethevans.church.opensongtablet.interfaces.RetrofitInterface {
    <methods>;
}

# Optional Netty / Reactor / Jetty / logging classes absent on Android (from AGP missing_rules.txt)
-dontwarn io.netty.internal.tcnative.AsyncSSLPrivateKeyMethod
-dontwarn io.netty.internal.tcnative.AsyncTask
-dontwarn io.netty.internal.tcnative.Buffer
-dontwarn io.netty.internal.tcnative.CertificateCallback
-dontwarn io.netty.internal.tcnative.CertificateCompressionAlgo
-dontwarn io.netty.internal.tcnative.CertificateVerifier
-dontwarn io.netty.internal.tcnative.Library
-dontwarn io.netty.internal.tcnative.SSL
-dontwarn io.netty.internal.tcnative.SSLContext
-dontwarn io.netty.internal.tcnative.SSLPrivateKeyMethod
-dontwarn io.netty.internal.tcnative.SSLSessionCache
-dontwarn io.netty.internal.tcnative.SessionTicketKey
-dontwarn io.netty.internal.tcnative.SniHostNameMatcher
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
-dontwarn org.apache.log4j.Level
-dontwarn org.apache.log4j.Logger
-dontwarn org.apache.log4j.Priority
-dontwarn org.apache.logging.log4j.Level
-dontwarn org.apache.logging.log4j.LogManager
-dontwarn org.apache.logging.log4j.Logger
-dontwarn org.apache.logging.log4j.message.MessageFactory
-dontwarn org.apache.logging.log4j.spi.ExtendedLogger
-dontwarn org.apache.logging.log4j.spi.ExtendedLoggerWrapper
-dontwarn org.eclipse.jetty.npn.NextProtoNego
-dontwarn org.eclipse.jetty.npn.NextProtoNego$ClientProvider
-dontwarn org.eclipse.jetty.npn.NextProtoNego$Provider
-dontwarn org.eclipse.jetty.npn.NextProtoNego$ServerProvider
-dontwarn reactor.blockhound.integration.BlockHoundIntegration

# Only re-add if R8 still fails on commons-compress after testing:
# -keep class org.apache.commons.compress.** { *; }
# -dontwarn org.apache.commons.compress.**

# PdfBox-Android
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.apache.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.stream.**
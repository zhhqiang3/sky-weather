# Keep Kotlinx Serialization generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.hq.skyweather.**$$serializer { *; }
-keepclassmembers class com.hq.skyweather.** {
    *** Companion;
}
-keepclassmembers @kotlinx.serialization.Serializable class com.hq.skyweather.** {
    *** Companion;
}

# ViewModel 由 ViewModelProvider 反射实例化，构造签名不能被擦除
-keep class com.hq.skyweather.ui.WeatherViewModel { *; }
-keepclassmembers class com.hq.skyweather.ui.WeatherViewModel {
    <init>(...);
}

# Retrofit
# Retrofit 通过反射调用接口方法，接口与其方法必须完整保留，否则运行时
# 会出现 ClassCastException / NoSuchMethodException（混淆后接口方法被整体抹掉）。
-keepattributes Signature, Exceptions, RuntimeVisibleAnnotations, AnnotationDefault
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# 保留本项目的 Retrofit 接口及其方法（注解必须一并保留，Retrofit 靠它解析路径）
-keep,allowobfuscation interface com.hq.skyweather.data.ForecastApi
-keep,allowobfuscation interface com.hq.skyweather.data.AirQualityApi
-keep,allowobfuscation interface com.hq.skyweather.data.QWeatherApi
-keep,allowobfuscation interface com.hq.skyweather.data.TencentWeatherApi
-keepclassmembers,allowobfuscation interface com.hq.skyweather.data.** {
    @retrofit2.http.* <methods>;
}
# Retrofit 依据泛型返回类型解析序列化器，需保留接口方法的泛型签名
-keep,allowobfuscation,allowshrinking class com.hq.skyweather.data.**Response
-keepattributes RuntimeVisibleParameterAnnotations,AnnotationDefault

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# 和风天气 JWT 用 Ed25519 签名（net.i2p.crypto:eddsa）。该库的验签分支引用了
# JDK 内部类 sun.security.x509.X509Key，Android 上没有也不需要（只走签名），忽略即可
-dontwarn sun.security.x509.X509Key
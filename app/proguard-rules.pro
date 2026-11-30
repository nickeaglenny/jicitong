# 计次通：纯离线应用，无反射框架。
# kotlinx.serialization 的生成器需要保留注解信息。
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# 保留数据模型及其序列化器（R8 规则由 kotlinx.serialization 提供，此处兜底）。
-keep class com.metrocommute.passadvisor.data.holiday.** { *; }

# 移除日志，避免发布包泄露输入。
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}
-keepattributes *Annotation*
-keep,includedescriptorclasses class com.oridex.agent.agent.**$$serializer { *; }
-keepclassmembers class com.oridex.agent.agent.** {
    *** Companion;
}

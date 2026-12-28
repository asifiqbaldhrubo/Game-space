# Shell.java finds Shizuku.newProcess by name at run time, so R8 must not rename or remove it.
-keepclassmembers class rikka.shizuku.Shizuku {
    *** newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}

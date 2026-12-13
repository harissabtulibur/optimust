package com.harissabtulibur.optimust.shizuku;

interface IOptimustShizukuService {
    // Official Shizuku UserService destroy transaction code
    void destroy() = 16777114;

    int getUid() = 1;
    boolean forceStopPackage(String packageName, int userId) = 2;
    String getProcessMemorySummary(String packageName) = 3;
}

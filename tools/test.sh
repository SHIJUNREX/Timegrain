#!/usr/bin/env bash
# ============================================================
#  TimeGrain · 单元测试入口
#  用法: bash tools/test.sh
#
#  为什么不用 gradle test：
#  这台机器的项目路径含中文（D:\工作区A\...），Gradle 把 classpath 传给
#  测试 worker 时中文路径被编码搞坏（打印出来是 D:\������A\...），
#  所以 testDebugUnitTest 一律报 ClassNotFoundException。
#  这里先让 Gradle 编译测试类，再用 JVM 直接跑 JUnit，绕开 worker。
# ============================================================
set -u
cd "$(dirname "$0")/.." || exit 1

JAVA="D:/AndroidDev/jdk/bin/java.exe"
CACHE="D:/AndroidDev/cache"

echo "== 编译测试类 =="
bash tools/build.sh compileDebugUnitTestKotlin 2>&1 | tail -4
if [ ! -f "app/build/tmp/kotlin-classes/debugUnitTest/com/timegrain/data/TimeUtilsTest.class" ]; then
    echo "编译失败：找不到测试类，先检查上面的输出"
    exit 1
fi

find_jar() {
    find "$CACHE" -name "$1" 2>/dev/null | head -1
}

JUNIT=$(find_jar "junit-4.13.2.jar")
HAMCREST=$(find_jar "hamcrest-core-1.3.jar")
KSTD=$(find_jar "kotlin-stdlib-*.jar")
if [ -z "$JUNIT" ] || [ -z "$KSTD" ]; then
    echo "找不到 junit 或 kotlin-stdlib，先跑一次 bash tools/build.sh assembleDebug"
    exit 1
fi

CP="app/build/tmp/kotlin-classes/debug;app/build/tmp/kotlin-classes/debugUnitTest;$KSTD;$JUNIT;$HAMCREST"

echo "== 运行 TimeUtilsTest =="
"$JAVA" -Dfile.encoding=UTF-8 -cp "$CP" org.junit.runner.JUnitCore com.timegrain.data.TimeUtilsTest

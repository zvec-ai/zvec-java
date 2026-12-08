# zvec-java

[English](README.md) | 简体中文

[![Maven Central](https://img.shields.io/maven-central/v/org.zvec/zvec-java.svg?label=Maven%20Central)](https://central.sonatype.com/artifact/org.zvec/zvec-java)
[![CI](https://github.com/zvec-ai/zvec-java/actions/workflows/ci.yml/badge.svg)](https://github.com/zvec-ai/zvec-java/actions/workflows/ci.yml)
[![Java 8+](https://img.shields.io/badge/Java-8%2B-orange.svg)](#安装)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

**zvec-java** 是 [Zvec](https://github.com/alibaba/zvec) 向量数据库 C API 的工业级 Java 语言绑定,底层基于 [JavaCPP](https://github.com/bytedeco/javacpp) 生成 JNI 绑定。JavaCPP 会从 `zvec/c_api.h` 自动生成 JNI 胶水代码,并将各平台原生库打包进 JAR、运行时自动解压加载,**无需任何手写 JNI 代码,也无需用户手动配置库路径**。

## 特性

- **JavaCPP + JNI**:由 JavaCPP 解析 `c_api.h` 自动生成低层绑定类 `ZvecNative` 与 JNI 胶水,兼顾性能与可维护性
- **跨平台开箱即用**:原生库(`libzvec_c_api` + `libjniZvecNative`)按 `平台-架构` 目录打进 JAR,运行时零配置自动加载
- **高层包装类**:在生成的 `ZvecNative` 之上提供类型安全、资源安全的 Java 对象
- **AutoCloseable 资源管理**:所有持有原生资源的对象均实现 `AutoCloseable`,支持 try-with-resources
- **丰富的索引支持**:HNSW、IVF、Flat、Invert(倒排)、Vamana、DiskANN、IVF-RaBitQ(zvec ≥ v0.7.0)及量化变体(FP16/INT8/INT4/RaBitQ,以及 zvec ≥ v0.8.1 起 IVF 上的乘积量化 PQ4/PQ8/OPQ/FastScan)。平台可用性与 zvec 本体一致:自 zvec v0.8.1 起,DiskANN 已覆盖本项目发布的全部平台(Linux x86_64/ARM64、macOS ARM64 与 Intel、Windows x86_64 与 ARM64),IVF-RaBitQ 覆盖除 Windows ARM64 之外的全部平台,后者原生层返回 `NotSupported`
- **文档迭代器**:支持对集合做快照遍历,可选择输出字段(`Collection.createIterator`,zvec ≥ v0.7.0)
- **分组向量检索**:最近邻结果按某个标量字段分桶返回,而不是一整个平铺列表(`Collection.groupByQuery`,zvec ≥ v0.8.1)—— 每个类目各取几条,而不是整页都是同一个类目
- **Jieba 全文索引开箱即用**:cppjieba 默认词表与 HMM 模型已编译进原生库(zvec ≥ v0.8.0),`jieba` 分词器无需任何额外配置 —— 不用下载、不用解压、也不用指定路径
- **多种数据类型**:支持 30 余种字段类型,包括各维度稀疏/稠密向量
- **Java 8+**:最低兼容 Java 8

## 安装

发布产物已上传 **Maven Central**,坐标为 `org.zvec:zvec-java`。加上依赖就是全部准备工作:JAR 内已经带了各平台原生库,**不需要单独安装原生库,也不需要配置任何库路径**。

**Maven**

```xml
<dependency>
    <groupId>org.zvec</groupId>
    <artifactId>zvec-java</artifactId>
    <version>0.9.0</version>
</dependency>
```

**Gradle**

```groovy
implementation 'org.zvec:zvec-java:0.9.0'
```

`org.bytedeco:javacpp` 会作为传递依赖自动引入,无需自己声明。运行环境要求 Java 8 及以上。

对外 API 都在 `org.zvec.binding` 包下:`Zvec`、`Collection`、`Doc`、`Schema`、`IndexParams`、`VectorQuery` 等都在这里,而不是 `org.zvec`。

### 选择哪个产物

版本号跟随内置的 zvec 原生库版本:`0.9.0` 对应 zvec v0.9.0,`0.8.1` 对应 zvec v0.8.1,`0.8.0` 对应 zvec v0.8.0-beta2,`0.7.0` 对应 zvec v0.7.0。

| 产物 | 内容 | 适用场景 |
|------|------|----------|
| *(不带 classifier)* | classes + **全部**受支持平台的原生库 | 想用一个依赖跑遍所有平台。最省事,体积最大。 |
| `macosx-arm64` | classes + macOS ARM64 原生库 | 部署平台确定,想要更小的体积。 |
| `macosx-x86_64` | classes + macOS Intel 原生库 | 同上,Intel Mac。 |
| `linux-x86_64` | classes + Linux x86_64 原生库 | 同上,Linux x86_64。 |
| `linux-arm64` | classes + Linux ARM64 原生库 | 同上,Linux ARM64。 |
| `windows-x86_64` | classes + Windows x86_64 原生库 | 同上,Windows x86_64。 |
| `windows-arm64` | classes + Windows ARM64 原生库 | 同上,Windows 上的原生 ARM64 JVM。 |
| `nolib` | classes,**不含**原生库 | 自己编译或分发 `zvec_c_api`,再让加载器指向它(见[原生库如何加载?](#原生库如何加载))。 |

指定单平台 classifier:

```xml
<dependency>
    <groupId>org.zvec</groupId>
    <artifactId>zvec-java</artifactId>
    <version>0.9.0</version>
    <classifier>linux-x86_64</classifier>
</dependency>
```

```groovy
implementation 'org.zvec:zvec-java:0.9.0:linux-x86_64'
```

受支持平台:macOS ARM64、macOS Intel(x86_64)、Linux x86_64、Linux ARM64、Windows x86_64、Windows ARM64。Linux 原生库在 `manylinux_2_28` 镜像中构建,要求 glibc 2.27 及以上,因此 Ubuntu 18.04+、Debian 10+、RHEL/CentOS 8+、Fedora 28+ 均可使用。两个 macOS 原生库从 0.8.0 起都以 11.0 为部署目标,即 macOS 11(Big Sur)及以上均可使用;**已发布的 0.7.0 macOS 原生库构建时没有指定部署目标,因此只能在 macOS 15 及以上加载。**

只有一个平台的索引集合是裁剪过的:zvec v0.9.0 已为[特性](#特性)中列出的全部架构编译 DiskAnn,但其 IVF-RaBitQ 的 arm64 kernel 不覆盖 Windows,因此 Windows ARM64 上的 IVF-RaBitQ 返回 `NotSupported`。其余能力(包括 jieba 全文分词)在全部六个平台上都可用。

在 Windows on ARM 上,以模拟方式运行的 x86_64 JVM 会向 JavaCPP 报告 `windows-x86_64`,因此会选中那个 classifier,同样可用;`windows-arm64` classifier 面向原生 ARM64 JVM。

接下来直接看[代码示例](#代码示例)即可,唯一需要的初始化调用是 `Zvec.initialize(null)`。

## 快速开始

以下内容是从源码构建绑定的流程,适用于开发调试,或者需要为发布产物未覆盖的平台/架构自行编译原生库的场景。如果只是想**使用** zvec-java,按[安装](#安装)加上 Maven Central 依赖就够了,可以直接跳到[代码示例](#代码示例)。

### 前置条件

| 工具 | 最低版本 | 用途 |
|------|---------|------|
| JDK  | 8       | 编译与运行 |
| Maven | 3.6    | 构建 |
| C++ 编译器 (clang / gcc / MSVC) | 支持 C++17 | JavaCPP 编译 JNI 胶水 |
| CMake + Ninja | 3.30 / 1.11 | 编译 Zvec C 库 |

### 获取源码(含子模块)

Zvec 核心以 **git submodule** 形式引入到 `./zvec`:

> **版本要求**:子模块当前指向 **zvec v0.9.0**(`af85220`)。相对 v0.8.1,C API 表面
> 没有变化 —— 同样是 380 个函数、69 个宏和 40 个类型,没有新增、删除或签名改动 —— 但本次
> 发布修正了这些函数所附带的默认值与约束说明,绑定层已跟进:HNSW 检索的 `ef` 默认值为 300,
> 而不是旧头文件所写的 40;DiskANN 的 `pq_chunk_num` 取 0 时会自动推导 chunk 数量,而不是
> 关闭乘积量化;IVF-RaBitQ 的 `total_bits` 取值为 1-9,0 表示使用默认值;无论是否开启 OPQ
> 旋转,PQ 都不再接受为 0 的 `opqIter` / `opqPqIter`;FTS 过滤器链新增了面向源码标识符的
> `code`。没有任何删除,因此 v0.7.0 至 v0.8.1 引入的能力(DiskANN / IVF-RaBitQ 索引与查询
> 参数、集合文档迭代器、I/O 后端自省、内嵌词表上的 jieba 全文检索、分组向量检索与 IVF
> 乘积量化)依然全部暴露。

```bash
git clone https://github.com/zvec-ai/zvec-java.git
cd zvec-java
git submodule update --init --recursive
```

### 编译 Zvec C 库

```bash
cd zvec
mkdir -p build && cd build
cmake .. -DCMAKE_BUILD_TYPE=Release -DBUILD_C_BINDINGS=ON -G Ninja
cmake --build . --target zvec_c_api -j
# 产物位于 zvec/build/lib/
cd ../..
```

> **CMake 4.x**:在 `cmake` 那一行加上 `-DCMAKE_POLICY_VERSION_MINIMUM=3.5`。
> zvec 的部分三方子工程仍声明了低于 3.5 的 `cmake_minimum_required`,CMake 4 会直接
> 拒绝 configure;zvec 自己的 iOS workflow 也传了同样的参数。

### 构建 Java 绑定

```bash
# 默认从子模块 ./zvec 读取头文件与库(zvec.home=${project.basedir}/zvec)
mvn package

# 若复用一个已存在的 Zvec 检出(例如同级目录),用 -Dzvec.home 覆盖:
mvn package -Dzvec.home=/path/to/zvec
```

构建期涉及的关键属性:

| 属性 | 默认值 | 说明 |
|------|--------|------|
| `zvec.home` | `${project.basedir}/zvec` | Zvec 核心根目录(子模块) |
| `zvec.include.path` | `${zvec.home}/src/include` | 头文件目录(JavaCPP parse) |
| `zvec.lib.path` | `${zvec.home}/build/lib` | 链接库目录(JavaCPP link) |

### 运行测试

```bash
mvn test
# 或指定 Zvec 位置
mvn test -Dzvec.home=/path/to/zvec
```

### 运行示例

打包生成的 fat JAR **已内置当前平台的原生库**,运行时无需任何库路径配置:

```bash
mvn package -DskipTests
java -jar target/zvec-java-0.9.1-SNAPSHOT-with-dependencies.jar
```

`0.9.1-SNAPSHOT` 是 `main` 在两次发布之间使用的版本号,指的是本地这份 checkout
构建出来的 JAR 文件名 —— 它不在 Maven Central 上,也无法作为依赖解析。要引入依赖,
请用[安装](#安装)小节里的已发布版本,那里的坐标永远不带 `-SNAPSHOT`。

### 对构建产物做冒烟测试

`scripts/smoke-test.sh` 会按消费者的方式加载一个已构建好的 JAR 并完整跑一遍:
JavaCPP 从 JAR 中解压出当前平台的原生库,然后真实地创建一个 collection、写入数据,
并分别用向量检索、jieba 全文检索和分组向量检索查询。它只依赖 JDK —— 不需要 Docker、不需要
Maven、也不需要 zvec 源码。

```bash
scripts/smoke-test.sh --jar target/zvec-java-0.9.1-SNAPSHOT.jar

# 也可以从 Maven 目录布局中解析 JAR,例如发布前从 Central Portal 下载的
# deployment bundle
scripts/smoke-test.sh --repo /tmp/central-staging --version 0.9.0
scripts/smoke-test.sh --repo /tmp/central-staging --version 0.9.0 --classifier linux-arm64
```

想证明产出的 `.so` 真的能在老发行版上加载,就要在 glibc 不高于文档所述下限的机器上
跑 —— 在更新的系统上通过说明不了什么。CI 的 **Publish JAR** 工作流正是这么做的:它的
`smoke-test` job 会在 bundle 已上传到 Central Portal、但仍停在 `VALIDATED` 状态、还没
人点 **Publish** 的窗口里,在两种 linux 架构的 `manylinux_2_28` 容器内各跑一次。

## 项目结构

```
zvec-java/
├── pom.xml                                          # Maven 构建(JavaCPP 插件两段式:parse + build)
├── zvec/                                            # git submodule:Zvec 核心
└── src/
    ├── main/java/org/zvec/binding/
    │   ├── presets/ZvecConfig.java                  # JavaCPP InfoMapper:指导解析 c_api.h
    │   ├── ZvecNative.java                          # 【自动生成】低层 JNI 绑定(勿手改,已在 .gitignore)
    │   ├── NativeSupport.java                        # String <-> const char* 等桥接工具
    │   ├── NativeLoader.java                         # 三级原生库加载器
    │   ├── Zvec.java                                # 顶层入口:初始化、版本、Collection 工厂
    │   ├── Collection.java                          # Collection 操作(增删改查、搜索)
    │   ├── CollectionOptions.java / CollectionSchema.java / CollectionStats.java
    │   ├── FieldSchema.java                         # 字段 Schema 定义
    │   ├── Doc.java                                 # 文档 CRUD(读写各类型字段)
    │   ├── IndexParams.java                         # 索引参数(HNSW/IVF/IVF-PQ/Flat/Invert/Vamana/DiskANN/IVF-RaBitQ)
    │   ├── PqQuantizerParams.java                   # v0.8.1 IVF 乘积量化配置
    │   ├── VectorQuery.java / GroupByVectorQuery.java / MultiQuery.java / SubQuery.java
    │   ├── GroupResult.java                         # v0.8.1 分组向量检索中的一个分组
    │   ├── FlatQueryParams.java / HnswQueryParams.java / IvfQueryParams.java /
    │   │   IvfRabitqQueryParams.java / DiskAnnQueryParams.java /
    │   │   VamanaQueryParams.java / FtsQueryParams.java  # 类型化查询参数,每种索引族一个
    │   ├── FtsPayload.java                          # jieba 全文检索载荷
    │   ├── DocIterator.java / IteratorOptions.java  # v0.7.0 集合迭代器
    │   ├── IoBackendType.java                       # v0.7.0 I/O 后端枚举
    │   ├── ConfigData.java / LogConfig.java
    │   ├── ZvecException.java
    │   └── DataType / IndexType / MetricType / QuantizeType / LogLevel / DocOperator / ErrorCode (枚举)
    └── test/java/org/zvec/binding/
        ├── ZvecTest.java                            # 基础 API 测试
        ├── TestSupport.java                         # 测试基类(守护式 init + 索引集合/向量助手)
        ├── DocCoverageTest.java                     # Doc 元数据/UTF-8/异常 强断言
        ├── SchemaIndexConfigCoverageTest.java       # Schema/IndexParams(out 参数)/Config/异常
        ├── CollectionQueryCoverageTest.java         # DML/DQL 强断言(query/update/delete/filter)
        │                                            #   以及 v0.8.1 分组检索
        ├── ApiCoverageTest.java                     # 更广的 API 面:枚举码、DiskANN/IVF-RaBitQ/FTS 参数、multi-query、迭代器、I/O 后端
        └── SearchIntegrationTest.java               # 端到端检索:纯 FTS、内嵌词表上的 jieba、向量 + FTS 混合、multi-query 多路子查询
```

## 代码示例

### 初始化与关闭

```java
// 使用默认配置初始化
Zvec.initialize(null);

// 自定义配置
try (ConfigData config = new ConfigData()) {
    config.setQueryThreadCount(4);
    config.setMemoryLimit(512 * 1024 * 1024L); // 512MB
    config.setConsoleLog(LogLevel.INFO);
    Zvec.initialize(config);
}

// 关闭(进程退出前调用)
Zvec.shutdown();
```

### 定义 Schema 并创建 Collection

```java
CollectionSchema schema = new CollectionSchema("my_collection");

// FP32 向量字段
try (FieldSchema vecField = new FieldSchema("embedding", DataType.VECTOR_FP32, false, 128)) {
    try (IndexParams hnsw = IndexParams.createHNSW(MetricType.L2, 32, 200)) {
        vecField.setIndexParams(hnsw);
    }
    schema.addField(vecField);
}

// 元数据字段
try (FieldSchema titleField = new FieldSchema("title", DataType.STRING, true, 0)) {
    schema.addField(titleField);
}

// 创建并打开 Collection
Collection coll = Zvec.createAndOpen("/tmp/my_db", schema, null);
schema.close();
```

### 插入与查询

```java
// 插入文档
List<Doc> docs = new ArrayList<>();
Doc doc = new Doc();
doc.setPK("doc_001");
doc.addStringField("title", "Hello Zvec");
doc.addVectorFP32Field("embedding", new float[128]); // 示意:全零向量
docs.add(doc);
coll.insert(docs);
Doc.freeDocs(docs);
coll.flush();

// 向量查询
try (VectorQuery query = new VectorQuery()) {
    query.setTopK(10);
    query.setFieldName("embedding");
    query.setQueryVector(new float[128]); // 查询向量

    List<Doc> results = coll.query(query);
    for (Doc d : results) {
        System.out.printf("id=%s, score=%.4f%n", d.getPK(), d.getScore());
    }
    Doc.freeDocs(results); // 结果由原生内存支持,用后必须释放
}
coll.close();
```

### 索引类型

```java
IndexParams hnsw   = IndexParams.createHNSW(MetricType.L2, 32, 200);
IndexParams hnswQ  = IndexParams.createHNSWQuantized(MetricType.IP, 32, 200, QuantizeType.FP16);
IndexParams ivf    = IndexParams.createIVF(MetricType.COSINE, 256, 100, false);
IndexParams flat   = IndexParams.createFlat(MetricType.L2);
IndexParams invert = IndexParams.createInvert(true, false); // 倒排,用于文本/标签

// IVF 乘积量化(zvec ≥ v0.8.1):8 个 chunk,每个 8 bit。createIvfPq 会替你选好
// QuantizeType.PQ;chunk 布局由引擎在建 schema 时按字段(维度/类型/度量)校验。
IndexParams ivfPq  = IndexParams.createIvfPq(
        MetricType.COSINE, 256, 100, false, PqQuantizerParams.pq8(8));

// PQ4 + FastScan,或 OPQ(学习旋转矩阵)并给出迭代次数:
IndexParams fast   = IndexParams.createIvfPq(
        MetricType.L2, 256, 100, false, PqQuantizerParams.pq4(16).withFastScan(true));
IndexParams opq    = IndexParams.createIvfPq(
        MetricType.L2, 256, 100, false, PqQuantizerParams.pq8(8).withRotation(10, 5));
```

### 分组向量检索(zvec ≥ v0.8.1)

```java
try (GroupByVectorQuery query = new GroupByVectorQuery()) {
    query.setFieldName("embedding");
    query.setGroupByFieldName("category");   // schema 里任意标量字段
    query.setQueryVector(new float[128]);
    query.setGroupCount(3);                  // 最多 3 个分组 ...
    query.setTopkPerGroup(2);                // ... 每组最多 2 条文档
    query.setOutputFields(new String[]{"title"});

    List<GroupResult> groups = coll.groupByQuery(query);
    for (GroupResult group : groups) {
        System.out.printf("category=%s (%d docs)%n",
                group.getGroupByValue(), group.getDocCount());
        for (Doc d : group.getDocs()) {
            System.out.printf("  id=%s, score=%.4f%n", d.getPK(), d.getScore());
        }
    }
    // 每个分组拥有自己的文档:查询与集合关闭后仍可读,释放时整组一起释放。
    GroupResult.freeGroupResults(groups);
}
```

## 依赖

| 依赖 | 版本 | 用途 | 许可证 |
|------|------|------|--------|
| `org.bytedeco:javacpp` | 1.5.14 | JNI 代码生成 + 跨平台原生库加载 | Apache-2.0 **或** GPL-2.0-or-later **或** GPL-2.0-with-classpath-exception；本项目按 Apache-2.0 使用 |
| `org.junit.jupiter:junit-jupiter` | 5.10.2 | 单元测试(仅 test scope)| EPL-2.0 |

## 架构

```
  Java 应用代码
       │
       ▼
  高层 API(Zvec / Collection / Doc / VectorQuery …)   类型安全 + AutoCloseable
       │
       ▼
  ZvecNative(JavaCPP 自动生成的 JNI 绑定)
       │  JavaCPP 生成的 JNI 胶水(libjniZvecNative)
       ▼
  libzvec_c_api.(so|dylib|dll)
       │
       ▼
  Zvec C++ 核心引擎
```

构建流程:JavaCPP `Parser` 解析 `c_api.h`(由 `presets/ZvecConfig` 指导)生成 `ZvecNative.java` → 编译 → JavaCPP `Generator/Compiler` 生成并编译 JNI 胶水为 `libjniZvecNative`,链接 `zvec_c_api` → 两者一并打进 JAR 的 `平台-架构` 目录。

## 常见问题

### 原生库如何加载?

原生库(`zvec_c_api` + JavaCPP JNI 胶水 `jnizvec`)由 `NativeLoader` 按**三级优先级**(从高到低)解析:

1. **第一级 · 显式路径**:设置 `-Dzvec.native.path=/dir` 或环境变量 `ZVEC_NATIVE_PATH`,即优先从该目录解析 `zvec_c_api`(内部通过 JavaCPP 的 `pathsFirst` + `platform.preloadpath` 实现)。适用于本地开发或使用自建/自定义原生库。
2. **第二级 · classpath / fat JAR**:默认行为——从 JAR 内 `平台-架构` 资源目录解压到临时目录并加载,**无需任何库路径配置**。
3. **第三级 · 系统库路径**:兜底回退到 `java.library.path` / `LD_LIBRARY_PATH` / `DYLD_LIBRARY_PATH` / `PATH`。

加载时按第一级 → 第二级 → 第三级依次尝试,三级均失败时会抛出**列明上述来源的可读 `UnsatisfiedLinkError`**,便于定位。

```bash
# 第一级:指向本地已构建的原生库目录
java -Dzvec.native.path=/path/to/zvec/build/lib -jar app.jar
# 或用环境变量
ZVEC_NATIVE_PATH=/path/to/zvec/build/lib java -jar app.jar
```

本地 `mvn package` 产出的 fat JAR 只含**构建时所在平台**的原生库;而 CI 的 **Publish JAR** 工作流会在各平台分别构建、聚合出**含全部平台原生库的多平台 fat JAR**(见 `.github/workflows/publish-jar.yml`)。发布到 Maven Central 的 `org.zvec:zvec-java` 就是这个多平台 JAR,同时还会发布[安装](#安装)一节中列出的单平台 classifier JAR 与 `nolib` JAR。

### jieba 分词器如何找到词表?

它已经不需要去找了。从 zvec v0.8.0 起,cppjieba 默认词表与 HMM 模型以 LZ4 压缩形式
编译进 `libzvec_c_api`,分词器首次使用时在内存里解压:不落盘、没有缓存目录、也没有
注册调用,因此创建 `jieba` 全文索引完全不需要配置。

确实要用外部词表时,外部词表的优先级更高。分词时的解析顺序(从高到低):

1. 字段级 `jieba_dict_dir` 额外参数 —— 通过 `IndexParams.createFTS("jieba", filters, "{\"jieba_dict_dir\":\"/opt/dict\"}")` 的 `extraParams` JSON 传入
2. `ZVEC_JIEBA_DICT_DIR` 环境变量
3. 编译进原生库的默认词表

外部目录里必须包含 `jieba.dict.utf8` 与 `hmm_model.utf8`。`user_dict_path` 会在选中的
词表(包括内嵌词表)之上追加自定义词条。

### `Collection.fetch()` 返回空 / InvalidArgument

`fetch()` 需要目标字段建立了 **forward index**(正排索引)。确保 schema 中为需要 fetch 的字段配置了正排索引,或改用 `query()`。

### 内存管理

- 所有实现了 `AutoCloseable` 的对象(`Collection`、`Doc`、`IndexParams`、`VectorQuery` 等)都应在 try-with-resources 块中使用,或在 finally 中显式 `close()`。
- `Collection.query()` / `Collection.fetch()` 返回的 `List<Doc>` 由原生内存支持,使用完毕后必须调用 `Doc.freeDocs(list)` 释放。

### `Doc.validate(...)`

Zvec C API 未提供文档级校验函数(`zvec_doc_validate` 不存在),该方法会抛出 `UnsupportedOperationException`;请改用 `CollectionSchema.validate()` / `FieldSchema.validate()`。

## 参与贡献

欢迎提 issue 和 pull request。构建环境、绑定遵循的约定、`NOTICE` 如何与 zvec 子模块保持同步,以及发布流程,见 [CONTRIBUTING.md](CONTRIBUTING.md)。安全问题请按 [SECURITY.md](SECURITY.md) 私下报告。本项目遵循[行为准则](CODE_OF_CONDUCT.md),变更记录见 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

本项目采用 **Apache License 2.0**,与 Zvec 主项目保持一致,详见 [zvec/LICENSE](zvec/LICENSE)。

### 第三方许可证说明

- **JavaCPP** (`org.bytedeco:javacpp:1.5.14`) 采用三重许可证:
  `Apache-2.0 或 GPL-2.0-or-later 或 GPL-2.0-with-classpath-exception`。
  本项目按 **Apache-2.0** 条款使用 JavaCPP。
- **JUnit 5** 仅在 `test` scope 中使用,许可证为 EPL-2.0,不会被打入发布的 JAR。
- 原生库 `zvec_c_api`(由 `zvec` 子模块构建)静态链接了 **RocksDB**;RocksDB 采用
  Apache License 2.0 与 GPLv2 双重许可,本项目按 **Apache-2.0** 条款使用。RocksDB 中唯一
  仅以 GPL 授权的部分是源自 PerconaFT 的 `range_tree` 锁管理器
  (`utilities/transactions/lock/range/`),而 zvec 从不使用悲观事务,因此这些目标文件不会
  被链接进发布的二进制。两条发布流水线都会强制校验这一点:每个待发布的原生库都会被扫描
  `range_tree` / `locktree` / `PessimisticTransaction` 符号,一旦出现即构建失败。
- cppjieba 的默认词表与 HMM 模型被编译进原生库 `zvec_c_api`,来自
  [cppjieba](https://github.com/yanyiwu/cppjieba),采用 **MIT** 许可证。

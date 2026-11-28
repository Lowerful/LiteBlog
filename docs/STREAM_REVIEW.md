# Stream 流与链式编程复盘

> 阶段性复盘（第 5 步后）。全部例子来自本项目真实代码，扫描自 `src/` 下 10 处 Stream 使用。

## 一、心智模型：Stream 不是容器，是"流水线说明书"

调用 `list.stream()` **不会遍历任何东西**，它只是把集合包成一个"流水线的起点"。一条完整的流水线固定三段式：

```
源（集合/数组/生成器）
  → 中间操作 0..n 个（map / filter / distinct / limit ...）
  → 终结操作 1 个（toList / collect / anyMatch / findFirst ...）
```

三条铁律：

1. **中间操作返回新 Stream、且是惰性的**——只登记"要做什么"，不执行
2. **终结操作触发真正执行**——没有终结操作，前面写多少中间操作都是空转
3. **Stream 一次性**——终结之后这条流作废，想再处理一遍必须从源重新 `.stream()`

判断一段 Stream 代码在干什么，永远先问一句：**终结操作是哪个？**找到它，前面整条链的含义就清楚了。

## 二、全过程解剖：`TagServiceImpl.setArticleTags` 的参数清洗

```java
List<String> names = tagNames.stream()     // ① 源
        .map(String::trim)                 // ② 中间：每个元素去首尾空格
        .filter(s -> !s.isEmpty())         // ③ 中间：剔除空串
        .distinct()                        // ④ 中间：去重
        .limit(10)                         // ⑤ 中间：最多 10 个
        .toList();                         // ⑥ 终结：触发执行并收集
```

### 每一节车厢的职责

| 环节 | 类型 | 做什么 | 输入 → 输出 |
|---|---|---|---|
| `tagNames.stream()` | 源 | 把 List 包装成流 | `Stream<String>`，**集合本身毫发无损** |
| `map(String::trim)` | 中间 | 一对一转换 | `" Java "` → `"java"`；Stream 元素类型不变（String→String） |
| `filter(s -> !s.isEmpty())` | 中间 | 按条件淘汰 | 谓词返回 false 的元素**当场出局，且不再进入后面的阶段** |
| `distinct()` | 中间 | 去重 | 内部维护已见过的元素集合（有状态操作） |
| `limit(10)` | 中间 | 截断 | 超过 10 个后的元素不再处理（有状态 + 可短路） |
| `toList()` | 终结 | 触发 + 收集 | 整条链在这里才真正执行，产出**不可变** List |

### 惰性的实际表现

假设输入是 `[" Java ", "", "java", "java"]`：

- `" Java "`：trim → `"java"` → filter 保留 → distinct（第一次见，保留）→ limit（第 1 个，放行）→ 收集
- `""`：trim → 还是 `""` → **filter 处出局**——distinct/limit/toList 根本不会处理它
- `"java"`（第二个）：一路保留到 distinct——**发现重复，丢弃**
- `""`（同上）

两个由惰性带来的、容易迷惑的推论：

1. **执行顺序是"逐元素纵贯"，不是"逐阶段横扫"**：顺序流里第一个元素先走完全程，再轮到第二个。`distinct`/`limit`/`sorted` 这类**有状态操作**需要缓冲例外，但整体仍是元素驱动的
2. **中间操作里抛的异常，堆栈定位在终结方法那一行**：因为代码是那一刻才跑的。排查 Stream 链里的 NPE 时别在 `map` 那行找，去 `toList()` 那行看堆栈

### 链式调用为什么能连起来

每个中间操作都返回 `Stream<T>`，所以返回值可以直接 `.下一个方法()`。这本质是**建造者模式的流水线变体**：每一步都产出一个"加了新配置的流水线对象"，源集合从未被修改。`String::trim` 这种写法是**方法引用**——`s -> s.trim()` 的简写，四种形式里本项目用到了两种：

| 形式 | 项目实例 |
|---|---|
| `类::实例方法`（元素作为接收者） | `String::trim`、`Tag::getName`、`ArticleListVO::getId` |
| `对象::实例方法` | `PATH_MATCHER::match`（语义上等价，实际写的是 lambda） |
| lambda 表达式 | `s -> !s.isEmpty()`、`err -> err.getField() + " " + ...` |

`类::实例方法` 稍微反直觉：`String::trim` 不是"调用 String 类的静态方法"，而是"把流里的元素当作接收者调用它的实例方法"——即对每个元素 `element.trim()`。

## 三、本项目使用过的中间方法（4 种，10 处）

| 方法 | 用在哪里 | 干什么 |
|---|---|---|
| `map` | ArticleServiceImpl ×3、TagServiceImpl ×2、GlobalExceptionHandler ×3、LoginInterceptor ×1 | 一对一转换：实体取字段（`Tag::getName`）、参数清洗（`String::trim`）、拼错误文案 |
| `filter` | TagServiceImpl | 剔除空串（谓词不满足的元素出局） |
| `distinct` | TagServiceImpl | 标签名去重 |
| `limit` | TagServiceImpl | 标签数量兜底截断（DTO 已限 10 个，这里是第二道防线） |

**记忆要点**：`map` 改"值"，`filter` 改"数量"（淘汰），`distinct/limit/sorted` 是有状态的（需要缓冲，元素多了它们是成本大头）。

## 四、本项目使用过的终结方法（4 种）

| 方法 | 用在哪里 | 干什么 |
|---|---|---|
| `toList()` | TagServiceImpl、ArticleServiceImpl ×3 | 收集为不可变 List（Java 16+ 的 `Stream.toList()`，不用写 Collector） |
| `collect(groupingBy + mapping + toList)` | ArticleServiceImpl.attachTags | 项目里最复杂的一处：把 `(articleId, name)` 行收集成 `Map<Long, List<String>>` |
| `anyMatch` | LoginInterceptor | 路径是否命中任一公开模式——谓词成立**立即短路返回**，不必遍历全部 |
| `findFirst` + `Optional` 链 | GlobalExceptionHandler ×3 | 取第一条校验错误；返回 `Optional<T>`，用 `.map(...)`/`.orElse(兜底)` 继续链 |

### `collect(groupingBy(...))` 值得单独说——它是 Collector 体系

`collect` 和 `toList` 的区别：`toList` 是"固定套路"（收集成 List），`collect` 是"自带菜谱"（Collector 描述如何归约）。项目里这条：

```java
tagMapper.selectByArticleIds(articleIds).stream()
        .collect(groupingBy(Tag::getArticleId,     // 一级：按什么分组 → Map 的 key
                 mapping(Tag::getName, toList()))) // 二级：每组里元素怎么再收集 → Map 的 value
```

读法：按 articleId 分组；每个组内的 Tag 对象再用 mapping 抽出 name、收集成 List。**两层菜谱嵌套**是 groupingBy 的标准形态。不加 mapping 的话，value 就是 `List<Tag>` 而不是 `List<String>`——这个"要不要再映射一层"的判断写两遍就熟了。

### `findFirst` 的链——注意后半段已经不是 Stream 了

```java
errors.stream()
      .findFirst()                    // 终结：产出 Optional<FieldError>
      .map(err -> err.getField() + ...) // Optional.map（不是 Stream.map！）
      .orElse("请求参数错误");          // Optional 的兜底
```

`findFirst()` 之后拿到的是 `Optional<T>`（"可能有值"的容器），后面的 `.map`/`.orElse` 是 **Optional 的方法**，碰巧也支持链式而已。两种 `.map` 名字相同、作用机制不同：Stream.map 对流里每个元素做，Optional.map 对"如果有的那一个"做。

## 五、还没用过、但值得认识的（按预期使用频率排序）

| 方法 | 类型 | 一句话 |
|---|---|---|
| `sorted(Comparator)` | 中间 | 排序；有状态。注意 Stream 排序 vs SQL `ORDER BY`——数据量大时永远让数据库排 |
| `flatMap` | 中间 | 一对多展平：`List<List<T>>` 拍平成 `List<T>`，或"一行变多行" |
| `forEach` | 终结 | 带副作用遍历；本项目用 for-each 循环替代了它（attachTags），循环体内多行逻辑时 for 更清晰 |
| `count` | 终结 | 计数（返回 long） |
| `allMatch` / `noneMatch` | 终结 | anyMatch 的兄弟，同样短路 |
| `reduce` | 终结 | 自定义归约（求和/合并）；`mapToInt(...).sum()` 是求和的更顺手写法 |
| `Collectors.toMap` | 终结 | 收集成 Map（key 冲突时要给合并函数，否则重复 key 直接抛异常——常见坑） |
| `Collectors.joining(", ")` | 终结 | 字符串拼接，生成 SQL IN 子句之类很好用 |
| `peek` | 中间 | 主要用途是调试：`peek(log::info)` 看元素流到哪了，不改变流水线 |

## 六、四个坑（项目里都已刻意规避）

1. **`Stream.toList()` 返回不可变 List**——对它 `add`/`set` 会抛 `UnsupportedOperationException`。需要可变结果用 `collect(Collectors.toList())` 或直接 `new ArrayList<>()`。本项目的收集结果全部只读，所以安全
2. **Stream 一次性**——终结后再调用任何方法抛 `IllegalStateException`。要复用就存"数据源"，每次现开一条流
3. **中间操作别写副作用**（改外部变量、发请求）——那是命令式思维套了函数式外壳，并行流下会出并发 bug
4. **不是所有循环都该换 Stream**——判断标准是"声明式转换"（一个东西变成另一个东西）用 Stream；多步有状态的过程逻辑，for 循环可读性更好。`attachTags` 里回填 tags 用 for、分组用 Stream，就是两种工具各司其职

## 七、一句话总结

> Stream = 用声明式语法描述"集合怎么变"，惰性中间操作搭流水线，终结操作按需触发。
> 先找终结方法读代码，先想业务变换写代码：转换用 `map`、淘汰用 `filter`、分组用 `collect(groupingBy)`、判断用 `xxxMatch`。

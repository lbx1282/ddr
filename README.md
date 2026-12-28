# ddr — Xilinx DDR4 MIG 的 Chisel 封装与 AXI 读写基准

本仓库提供一个基于 Chisel 的 Xilinx DDR4 SDRAM MIG 2.2 封装，以及配套的顺序/随机读写和读延迟测试模块。它关注的是 **DDR4 物理接口访问和 AXI 吞吐/延迟测量**，不是 RDMA 数据通路模块。


## 特性

- 直接导出 DDR4 引脚，可配合 Xilinx DDR4 MIG 2.2 IP 使用；
- `DDR_DRIVER` 提供 `512 bit` 数据宽的 AXI4 slave 接口，以及可选的 `32 bit` AXI-Lite 控制接口；
- 自动产生 `user_clk` / `user_rst`，其中 `user_rst` 在 MIG 校准完成前保持有效；
- 附带多个 AXI 测试模块，适合做板级读写带宽、读延迟和读写的 bring-up 观测。

## 目录结构

```text
.
├── README.md
├── src/
│   ├── Interface.scala             # DDRPin：DDR4 引脚 Bundle
│   ├── DDR4_mig_blackbox.scala     # DDR4 MIG IP BlackBox
│   ├── DDR_driver.scala            # DDR_DRIVER：MIG 封装，导出 AXI/控制接口
│   ├── DDRTOP.scala                # 顶层示例：DDR_DRIVER + ddrSeqWriteTop
│   ├── Elaborate.scala             # Elaboration 示例（目前为注释状态）
│   └── example/
│       ├── ddrSeqWriteTop.scala    # 顺序写基准（DDRTOP 当前使用的模块）
│       ├── ddrSeqReadTop.scala     # 顺序读基准
│       ├── ddrRandomWriteTop.scala # 随机写示例
│       ├── ddrRandomReadTop.scala  # 随机读示例
│       ├── ddrReadLatencyTop.scala # 读延迟示例
│       └── test/                   # 作者的历史测试结果与截图
└── sv/                             # MIG 相关 XDC 约束
```

## 总体结构

```text
          VIO：enable / datasize
                    │
              ddrSeqWriteTop
             （AXI4 master）
                    │  AXI4，512 bit 数据
                    ▼
  ┌─────────────────────────────────────┐
  │            DDR_DRIVER               │
  │  DDR4_mig_blackbox（MIG 2.2 IP）   │
  └─────────────────────────────────────┘
          │                    │
     user_clk / user_rst      DDRPin
                                 ▼
                            DDR4 SDRAM
```

`DDRTOP` 是一个可直接进行写带宽测试的顶层示例；它不是通用 SoC 顶层。

## 主要接口与模块

### `DDRPin`

`src/Interface.scala` 中的 `DDRPin` 是 DDR4 引脚和时钟的 Bundle，包含地址、Bank、CKE、ODT、时钟、复位、`dq[71:0]`、`dqs_t[17:0]`、`dqs_c[17:0]` 等。

### `DDR_DRIVER`

```scala
class DDR_DRIVER(
  ENABLE_AXI_CTRL: Boolean = true,
  BOARD: String = "u200",
  CHANNEL: Int = 0,
  IP_CORE_NAME: String = "ddr4_0"
) extends RawModule
```

主要作用：

- 例化 `DDR4_mig_blackbox`，把 AXI4 和 DDR 引脚接到 MIG IP；
- 输出 MIG 的 `user_clk`、`user_rst`（`ui_clk_sync_rst | ~init_calib_complete`）；
- 暴露 512 bit 数据宽的 AXI slave 接口；
- `ENABLE_AXI_CTRL = true` 时额外暴露 32 bit AXI-Lite 控制端口；
- `getTCL()` 打印一段用于在 Vivado 中创建 MIG IP 的 `create_ip` / `set_property` 配置。

默认配置对应 `BOARD = "u200"`、`CHANNEL = 0`、`IP_CORE_NAME = "ddr4_0"`。具体 MIG 参数（DDR4 类型、数据宽度、地址宽度、时钟等）以 `getTCL()` 中的配置为准。

### 示例测试模块

| 模块 | 作用 | 关键接口/参数 |
|---|---|---|
| `ddrSeqWriteTop` | 顺序写带宽测试，`DDRTOP` 当前实例化它 | `enable`、`datasize`；AXI AWLEN 最大 63（64 beat × 64 B = 4 KiB）；最多 8 笔在途；输出 AW/W/B 延迟、总字节数、错误计数等 |
| `ddrSeqReadTop` | 顺序读测试 | 参数 `addrWidth=34`、`maxOutstanding=8`；目前没有在 `DDRTOP` 中实例化 |
| `ddrRandomWriteTop` | 随机写测试示例 | 通过 VIO 控制地址和数据长度 |
| `ddrRandomReadTop` | 随机读测试示例 | 同上 |
| `ddrReadLatencyTop` | 读延迟测量示例 | 观察请求到返回的时钟周期 |

`ddrSeqWriteTop` 使用固定测试数据 `0x12345678`，AWID 固定为 0 以保证 B 响应与 AW 顺序一致。它适合测带宽和时序，不做数据完整性校验。

## 使用流程

1. 克隆本仓库，并放入已有 Chisel 3 工程中。
2. 在 Vivado 中创建 DDR4 MIG 2.2 IP。IP 名称需与 `DDR_DRIVER` 的 `IP_CORE_NAME` 一致（默认 `ddr4_0`）；也可以从 `DDR_DRIVER.getTCL()` 的打印结果开始修改。
3. 在顶层例化 `DDR_DRIVER`，把 `ddrpin` 接到板级管脚，将 AXI master（如 `ddrSeqWriteTop`）接到 `axi`，并等待 `user_rst` 释放后再发起事务。
4. 按所用板卡调整 `sv/` 中的 XDC 和 MIG 配置。

仓库里没有直接可用的 `build.sbt` / Mill 工程和完整的 elaboration 脚本，`src/Elaborate.scala` 目前也是注释状态；需要把 `src` 并入提供 `common.*`、`BaseVIO`、`BaseILA` 的父工程，或自行补齐相应依赖和构建入口。

## 历史测试结果

在 [src/example/test/README.md](src/example/test/README.md) 中记录了当时的观测结果：

| 项目 | 结果 |
|---|---:|
| 顺序写 | 17.18 GB/s |
| 顺序读 | 18.10 GB/s |
| 读延迟 | 22–32 个时钟周期；地址为 0x400 的倍数时约 22 周期，多数为 27 周期 |

随机读写截图也在 `src/example/test/` 下。以上是特定板卡、时钟和 MIG 配置下的历史记录，不代表在其他板卡上的保证值。

## 注意事项

- `getTCL()` 只是打印 TCL，并不会自动在 Vivado 中创建 IP；需要实际生成 MIG IP 并让模块名匹配。
- `DDRTOP` 当前只接了写基准，`read_test` 在源码里是注释掉的；做读测试需要自行实例化和连线。
- 默认 MIG 配置按 `u200` / `DDR4 MIG 2.2` 编写。换板卡、颗粒、通道或位宽时，需同步修改 `getTCL()` 中的参数、XDC 和地址映射。
- `user_rst` 已包含 MIG 校准未完成的条件，使用 AXI 接口前应先确认 `user_rst == 0`。
- 带宽/延迟数据依赖 Vivado 版本、MIG 配置、时钟、AXI burst 长度和在途数，不建议脱离测试条件单独引用。

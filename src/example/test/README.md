# test result

#DDR4写速率：

| datasize | write_cycles | write_bytes | speed GB/s |
| --- | --- | --- | --- |
| 00 | 3FF | CE00/DAC0 | 14.40/15.29 |
| 01 | 3FF | C280/C800 | 13.60/13.98 |
| 02 | 3FF | C240/CC00 | 13.58/14.26 |
| 03 | 3FF | D800/E300 | 15.10/15.87 |
| 04 | 3FF | C580/E380 | 13.80/15.90 |
| 05 | 3FF | DF80/E280 | 15.63/15.84 |
| 06 | 3FF | E000/CCC0 | 15.66/14.32 |
| 07 | 3FF | CA00/E000 | 14.12/15.66 |
| 0F | 3FF | E400/E000 | 15.94/15.66 |

[src/example/test/image.png](src/example/test/image.png)

#DDR4写延迟：

datasize=03
avg_latency=write_latency_total/b_trans_count*3.33  ns

| datasize | 00 | 01 | 02 | 03 | 04 | 05 | 06 | 07 | 0F |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| write_latency_total（cycles） | 1013 | 1024 | 1022 | 1026 | 1022 | 1029 | 1023 | 1022 | 1029 |
| b_trans_count | 897 | 389 | 259 | 225 | 179 | 151 | 128 | 112 | 57 |
| avg_latency (ns) | 3.76 | 8.77 | 13.14 | 15.18 | 19.01 | 22.69 | 26.61 | 30.39 | 60.12 |

datasize=03
1020/227=4.49     14.96ns       1025/219=4.68    15.59ns
datasize=02     1022/259=3.95      1008/309=3.26  取不同测试相差2~3ns
datasize=01       1023/400=2.56    8.52ns  1024/389=2.63   8.77ns

注：DDR SeqwriteTop计算的延迟是 aw→w→b，而读延迟是ar→rlsat 对应完整burst事务完成时间

#DDR4读速率：

理论满带宽读速度：
64 Byte/cycle × 300 MHz / 2^30 ≈ 17.88 GiB/s

read_cycles_total = 0x25 表示最近完成的一笔 8-beat 读 burst 延迟是 37 cycles。
可以用 512B / 37 cycles 算单 burst 表观速率，约 3.87 GB/s。
但多 outstanding 测真实吞吐率，还是用 Δtotal_read_bytes / Δactive_cycles。

| datasize | 00 | 01 | 02 | 03 | 04 | 05 | 06 | 07 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| read_bytes_total | 3FC0/4900 | 8D00/7B40 | AB00/B900 | EB00/D140 | DE80/DCC0 | DD00/DEC0 | FA40/DE80 | DE80/FDC0 |
| read_cycles_total | 3FF | 3FF | 3FF | 3FF | 3FF | 3FF | 3FF | 3FF |
| throughput (GB/s) | 4.46/5.10 | 9.86/8.62 | 11.95/12.93 | 16.43/14.63 | 15.56/15.43 | 15.45/15.57 | 17.18/15.56 | 15.56/17.74 |

结果：
[src/example/test/ddr4_read_throughput_vs_datasize_trimmed_left.png]

datasize从0-3吞吐量上升明显，03以后进入相对稳定区，06附近达最高吞吐17GB/s左右，07时最高17.74GB/s
avg_latency：整个burst=beat*64=(datasize+1)*64B，在300MHz的时钟下的AXI事务完成延迟

### read latency

| datasize | latency_sum (cycles) | done_bursts | avg_latency | avg_latency (ns) |
| --- | --- | --- | --- | --- |
| 03 | 7226 | 210 | 34.41 | 114.58 |
| 04 | 6244 | 183 | 34.12 | 113.62 |
| 05 | 5952 | 169 | 35.22 | 117.28 |
| 06 | 5273 | 146 | 36.12 | 120.27 |
| 07 | 4729 | 127 | 37.24 | 124.00 |

write_cycles_total := cycle_count - write_start_cycle
datasize不变 重跑一次也会有轻微变化 例：
datasize=5时,done_bursts=170,latency_sum=5968cycles   avg_latency=35.1即35.1*3.33=116.9 ns；
datasize=6时,done_bursts=125,latency_sum=4690cycles   avg_latency=37.52即124.94ns；
datasize=7时,done_bursts=111, latency_sum=4261 cycles   avg_latency=38.39即127.83ns.

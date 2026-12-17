package ddr

import chisel3._
import chisel3.util._
import javax.swing.InputMap
import common._
import common.storage._
import common.axi._
import common.ToZero
import chisel3.experimental.{DataMirror, requireIsChiselType,Analog}
import chisel3.experimental.{withClock, withReset, withClockAndReset}

 
///////////////////////
// class ddrSeqReadTop extends Module {


//     val io = IO(new Bundle {
//         val axi = new AXI(64,512,4,0,8)

//         // VIO控制
//         val enable = Input(Bool())
//         val datasize = Input(UInt(8.W))

//         // 统计输出
//         val total_read_bytes =Output(UInt(64.W))
//         val read_cycles_total =Output(UInt(32.W))
//         val read_bytes_last   = Output(UInt(32.W))
//     })

//     io.axi.init()

//     // AXI默认信号
//     io.axi.aw.valid := 0.U
//     io.axi.w.valid  := 0.U
//     io.axi.b.ready  := 1.U
//     io.axi.ar.valid := 0.U
//     io.axi.r.ready  := 0.U



//     val idle :: read_ar :: read_data :: Nil = Enum(3)
//     val state =RegInit(idle)
//     val ar_id =RegInit(0.U(4.W))
//     val cycle_count =RegInit(0.U(32.W))

//     val burst_len_req = Mux(io.datasize > 63.U, 63.U, io.datasize)
//     val burst_len = RegInit(0.U(8.W))
//     val burst_beats = burst_len + 1.U
//     val burst_bytes = (burst_beats << 6).asUInt
//     val read_addr = RegInit(0.U(64.W))

//     val read_start_cycle =RegInit(0.U(32.W))
//     val read_cycles_reg = RegInit(0.U(32.W))
//     val total_read_bytes_reg =RegInit(0.U(64.W))
//     val read_bytes_last_reg = RegInit(0.U(32.W))

//     val read_cycles = cycle_count - read_start_cycle
//     val ar_fire = io.axi.ar.valid && io.axi.ar.ready
//     val r_fire  = io.axi.r.valid  && io.axi.r.ready
//     val r_last  = io.axi.r.bits.last.asBool

//     cycle_count := cycle_count + 1.U

//     io.total_read_bytes := total_read_bytes_reg
//     io.read_cycles_total := read_cycles_reg
//     io.read_bytes_last := read_bytes_last_reg

//     switch(state){
//             is(idle){

//             when(io.enable){
//                 state :=read_ar
//             }
//         }

//         // AXI Read Address Channel
//         is(read_ar){
//             io.axi.ar.valid := 1.U
//             io.axi.ar.bits.id :=ar_id
//             io.axi.ar.bits.addr :=read_addr
//             io.axi.ar.bits.len :=burst_len_req
//             io.axi.ar.bits.size :=6.U
//             io.axi.ar.bits.burst :=1.U

//             when(ar_fire){
//                 burst_len := burst_len_req
//                 read_start_cycle :=cycle_count
//                 state :=read_data
//             }

//         }

//         // AXI Read Data Channel
//         is(read_data){
//             io.axi.r.ready := 1.U

//             when(r_fire && r_last){
//                     read_cycles_reg :=read_cycles
//                     read_bytes_last_reg := burst_bytes
//                     total_read_bytes_reg := total_read_bytes_reg + burst_bytes
//                     ar_id :=ar_id + 1.U
//                     read_addr := read_addr + burst_bytes

//                     state :=idle
//                 }
//             }

//         }

//     }

class ddrSeqReadTop(addrWidth: Int = 34, maxOutstanding: Int = 8) extends Module {

    require(maxOutstanding <= 16, "AXI ID width is 4, so maxOutstanding should be <= 16")

    val io = IO(new Bundle {
        val axi = new AXI(addrWidth, 512, 4, 0, 8)

        // VIO 控制
        val enable = Input(Bool())
        val datasize = Input(UInt(8.W))

        // 统计输出
        val total_read_bytes  = Output(UInt(64.W))
        val last_latency   = Output(UInt(32.W))  // 最近完成的一笔 burst 的 AR->RLAST 延迟
        val read_bytes_last   = Output(UInt(32.W))
        val r_beats = Output(UInt(64.W))

        // 多 outstanding 调试/带宽统计
        val active_cycles = Output(UInt(64.W))
        val outstanding   = Output(UInt(5.W))
        val issued_bursts = Output(UInt(64.W))
        val done_bursts   = Output(UInt(64.W))
        val latency_sum  = Output(UInt(64.W))
    })

    io.axi.init()

    // ============================
    // AXI 默认信号
    // ============================

    io.axi.aw.valid := false.B
    io.axi.w.valid  := false.B
    io.axi.b.ready  := true.B

    io.axi.ar.valid := false.B
    io.axi.r.ready  := false.B


    // ============================
    // FSM
    // ============================

    val idle :: running :: Nil = Enum(2)
    val state = RegInit(idle)


    // ============================
    // 寄存器
    // ============================

    val ar_id = RegInit(0.U(4.W))
    val read_addr = RegInit(0.U(addrWidth.W))

    val cycle_count = RegInit(0.U(32.W))
    val active_cycles_reg = RegInit(0.U(64.W))

    val outstanding_reg = RegInit(0.U(5.W))

    val total_read_bytes_reg = RegInit(0.U(64.W))
    val read_cycles_reg      = RegInit(0.U(32.W))
    val latency_sum_reg = RegInit(0.U(64.W))
    val read_bytes_last_reg  = RegInit(0.U(32.W))

    val issued_bursts_reg = RegInit(0.U(64.W))
    val done_bursts_reg   = RegInit(0.U(64.W))
    val r_beats_reg = RegInit(0.U(64.W))


    // 每个 ID 是否还有未完成请求
    val id_busy = RegInit(VecInit(Seq.fill(16)(false.B)))

    // 每个 ID 对应的 AR 发出时间，用于计算最近完成 burst 的延迟
    val id_start_cycle = RegInit(VecInit(Seq.fill(16)(0.U(32.W))))


    // ============================
    // burst 参数
    // ============================

    // datasize 仍然表示 ARLEN
    // datasize = 3 表示 4 beats
    // datasize = 63 表示 64 beats = 4096B
    val burst_len_req = Mux(io.datasize > 63.U, 63.U, io.datasize)

    // enable 拉高进入 running 时锁存，避免运行中 VIO 改 datasize
    val burst_len = RegInit(0.U(8.W))
    val burst_beats = burst_len + 1.U
    val burst_bytes = (burst_beats << 6).asUInt


    // ============================
    // AXI fire
    // ============================

    val ar_fire = io.axi.ar.valid && io.axi.ar.ready
    val r_fire = io.axi.r.valid && io.axi.r.ready
    val r_last = io.axi.r.bits.last.asBool
    val r_done = r_fire && r_last
    val r_id = io.axi.r.bits.id

    val cur_latency = cycle_count - id_start_cycle(r_id)

    // ============================
    // 输出
    // ============================

    io.total_read_bytes := total_read_bytes_reg
    io.last_latency     := read_cycles_reg
    io.read_bytes_last  := read_bytes_last_reg

    io.active_cycles := active_cycles_reg
    io.outstanding   := outstanding_reg
    io.issued_bursts := issued_bursts_reg
    io.done_bursts   := done_bursts_reg
    io.latency_sum  := latency_sum_reg
    io.r_beats := r_beats_reg


    // 全局周期计数
    cycle_count := cycle_count + 1.U


    // ============================
    // 状态机
    // ============================

    switch(state) {

        is(idle) {

            when(io.enable) {
                // 开始一次新的连续读测试
                burst_len := burst_len_req
                ar_id := 0.U
                read_addr := 0.U
                outstanding_reg := 0.U

                r_beats_reg := 0.U
                total_read_bytes_reg := 0.U
                read_bytes_last_reg := 0.U

                active_cycles_reg := 0.U
                issued_bursts_reg := 0.U
                done_bursts_reg := 0.U

                read_cycles_reg := 0.U
                latency_sum_reg := 0.U
                for (i <- 0 until 16) {
                    id_busy(i) := false.B
                    id_start_cycle(i) := 0.U
                }

                state := running
            }
        }


        is(running) {
            active_cycles_reg := active_cycles_reg + 1.U
            // R 通道持续接收
            io.axi.r.ready := true.B

            //每个R beat= 64byte
            when(r_fire) {
                r_beats_reg := r_beats_reg + 1.U
                total_read_bytes_reg := total_read_bytes_reg + 64.U
            }

            // 当前 ar_id 没有未完成事务，并且 outstanding 没满，才允许继续发 AR
            val can_issue_ar =io.enable && !id_busy(ar_id) && (outstanding_reg < maxOutstanding.U(5.W))

            when(can_issue_ar) {
                io.axi.ar.valid := true.B
                io.axi.ar.bits.id    := ar_id
                io.axi.ar.bits.addr  := read_addr
                io.axi.ar.bits.len   := burst_len
                io.axi.ar.bits.size  := 6.U
                io.axi.ar.bits.burst := 1.U
            }


            // AR 请求被 MIG 接收
            when(ar_fire) {

                id_busy(ar_id) := true.B
                id_start_cycle(ar_id) := cycle_count
                ar_id := ar_id + 1.U

                read_addr := (read_addr + burst_bytes.pad(addrWidth))(addrWidth - 1, 0)
                issued_bursts_reg := issued_bursts_reg + 1.U
            }


            // 一个完整读 burst 返回完成
            when(r_done) {
                id_busy(r_id) := false.B
                read_cycles_reg := cur_latency
                latency_sum_reg := latency_sum_reg + cur_latency.pad(64)

                read_bytes_last_reg := burst_bytes.pad(32)
                done_bursts_reg := done_bursts_reg + 1.U
            }

            // outstanding 数量更新
            when(ar_fire && !r_done) {
                outstanding_reg := outstanding_reg + 1.U
            } .elsewhen(!ar_fire && r_done && outstanding_reg =/= 0.U) {
                outstanding_reg := outstanding_reg - 1.U
            }

            // enable 拉低后，不再发新 AR
            // 等所有 RLAST 回来后再回 idle
            when(!io.enable && outstanding_reg === 0.U) {
                state := idle
            }
        }
    }
}

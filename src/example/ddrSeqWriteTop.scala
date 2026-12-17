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

// class DDRTOP extends RawModule {
//     /////////ddr0 input clock
//     //val ddr0_sys_100M_p=IO(Input(Clock()))   
//     //val ddr0_sys_100M_n=IO(Input(Clock()))                    
//     val ddr_pin     = IO(new DDRPin())
//     ///////////ddr0 PHY interface  
//     val DDR0 = Module(new DDR_DRIVER(ENABLE_AXI_CTRL		=true))
//     DDR0.getTCL();
//     //val testFSM = withClockAndReset(sysClk, false.B){Module(new(ddrFSM))}
//     val rst=Wire(Bool())
//     val clk=Wire(Clock())

//     /*			DDR0 INTERFACE		*/
//     val axi         = Wire(Flipped(new AXI(64,512,4,0,8)) )
//     axi.init();
//     val axi_ctrl    = Wire(Flipped(new AXI(32,32,0,0,0)))
//     axi_ctrl.init();
//     /// axi init
//     ToZero(axi.aw.bits)
//     ToZero(axi.w.bits)
//     ToZero(axi.ar.bits)
//     ToZero(axi.r.bits)
//     ToZero(axi.b.bits)
//     ////  axi_ctrl init
//     // ToZero(axi_ctrl.aw.bits)
//     // ToZero(axi_ctrl.w.bits)
//     // ToZero(axi_ctrl.ar.bits)
//     // ToZero(axi_ctrl.r.bits)
//     // ToZero(axi_ctrl.b.bits)
//     // axi_ctrl.aw.valid       :=0.U
//     // axi_ctrl.w.valid             :=0.U
//     // axi_ctrl.b.ready             :=1.U
//     // axi_ctrl.ar.valid            :=0.U
//     // axi_ctrl.r.ready             :=1.U

//     /////   ILA


//     ///
//     DDR0.io.ddrpin<>ddr_pin
//     axi<>DDR0.io.axi
//     axi_ctrl<>DDR0.io.axi_ctrl.get


///////////////////////
// class ddrSeqWriteTop extends Module {

//     val io = IO(new Bundle{
//         val axi = new AXI(64,512,4,0,8)

//         val enable = Input(Bool())
//         val datasize = Input(UInt(8.W))

//         val total_write_bytes = Output(UInt(64.W))
//         val write_cycles_total= Output(UInt(32.W))
//         // val outstanding       = Output(UInt(8.W))
//         val ideal_cycles_total = Output(UInt(64.W))
//         val all_cycles_total   = Output(UInt(64.W))
//         val w_count_out       = Output(UInt(8.W))
//         // val trans_count       = Output(UInt(32.W))
//         // val start_count       = Output(UInt(32.W))
//     })

//     io.axi.init()

//     val total_bytes =RegInit(0.U(64.W))
//     val outstanding = RegInit(0.U(8.W))
//     val last_cycles =RegInit(0.U(32.W))
//     val ideal_cycles_total_reg = RegInit(0.U(64.W))
//     val all_cycles_total_reg   = RegInit(0.U(64.W))
//     // val trans_count = RegInit(0.U(32.W))
//     // val start_count = RegInit(0.U(32.W))
//     io.total_write_bytes := total_bytes
//     io.write_cycles_total := last_cycles
//     io.ideal_cycles_total := ideal_cycles_total_reg
//     io.all_cycles_total   := all_cycles_total_reg
//     // io.outstanding     := outstanding
//     // io.trans_count        :=trans_count
//     // io.start_count        :=start_count

//     val idle :: write_aw :: write_data :: write_resp :: Nil = Enum(4)
//     val state = RegInit(idle)
//     val cycle_count =RegInit(0.U(32.W))
//     val start_cycle =RegInit(0.U(32.W))

//     val write_cycles = cycle_count - start_cycle
//     val burst_len_req = Mux(io.datasize > 63.U, 63.U, io.datasize)
//     val burst_len = RegInit(0.U(8.W))
//     val burst_beats = burst_len + 1.U
//     val ideal_cycles = (burst_beats + 1.U).pad(32)
//     // burst_bytes = beats * 64 = beats << 6
//     val burst_bytes = (burst_beats << 6).asUInt


//     val w_count =RegInit(0.U(8.W))
//     val aw_addr = RegInit(0.U(64.W))
//     val aw_id   = RegInit(0.U(4.W))

//     io.w_count_out := w_count
//     cycle_count := cycle_count + 1.U

//     //AXI fire
//     val aw_fire = io.axi.aw.valid && io.axi.aw.ready
//     val w_fire  = io.axi.w.valid  && io.axi.w.ready
//     val b_fire  = io.axi.b.valid  && io.axi.b.ready

//     switch(Cat(aw_fire, b_fire)) {
//         is("b10".U) {
//             outstanding := outstanding + 1.U
//         }

//         is("b01".U) {
//             outstanding := outstanding - 1.U
//         }

//         is("b11".U) {
//             outstanding := outstanding
//         }
//     }
//     // AXI默认
//     io.axi.aw.valid := 0.U
//     io.axi.w.valid  := 0.U
//     io.axi.b.ready  := 0.U

//     switch(state){

//         is(idle){

//             when(!io.enable){
//                 all_cycles_total_reg := 0.U
//                 ideal_cycles_total_reg := 0.U
//                 total_bytes := 0.U
//                 aw_addr := 0.U
//                 aw_id   := 0.U
//                 w_count := 0.U
//             }.otherwise{
//                 state := write_aw
//             }
//         }


//         is(write_aw){
//             io.axi.aw.valid := 1.U
//             io.axi.aw.bits.id :=aw_id
//             io.axi.aw.bits.addr :=aw_addr
//             io.axi.aw.bits.len :=burst_len_req
//             io.axi.aw.bits.size :=6.U
//             io.axi.aw.bits.burst :=1.U

//             when(aw_fire){
//                 //latch the burst after aw_fire
//                 burst_len := burst_len_req
//                 start_cycle :=cycle_count
//                 // start_count := start_count + 1.U
//                 w_count:=0.U
//                 state:=write_data
//             }
//         }

//         is(write_data){
//             io.axi.w.valid := 1.U
//             io.axi.w.bits.data :="h12345678".U
//             io.axi.w.bits.strb :="hffffffffffffffff".U
//             io.axi.w.bits.last :=(w_count===burst_len)

//             when(w_fire){
//                 when(w_count===burst_len){
//                     state:=write_resp
//                 }
//                 .otherwise{
//                     w_count :=w_count+1.U
//                 }
//             }

//         }

//         is(write_resp){
//             io.axi.b.ready:=1.U

//             when(b_fire){
//                 //last burst
//                 last_cycles := write_cycles
//                 all_cycles_total_reg :=all_cycles_total_reg + write_cycles.pad(64)
//                 when(write_cycles === ideal_cycles) {
//                     ideal_cycles_total_reg :=ideal_cycles_total_reg + write_cycles.pad(64)
//                 }
//                 total_bytes :=total_bytes + burst_bytes
//                 aw_addr := aw_addr + burst_bytes
//                 aw_id := aw_id + 1.U
//                 // speed :=((io.datasize+1.U)*64.U*300000000.U*1000.U) / (write_cycles*1073741824.U)
//                 //247 represents 0.247GB/s
//                 // trans_count := trans_count + 1.U
//                 state:=idle
//             }
//         }
//     }

// }

class ddrSeqWriteTop extends Module {

    val io = IO(new Bundle{
        val axi = new AXI(64,512,4,0,8)

        val enable = Input(Bool())
        val datasize = Input(UInt(8.W))

        val total_write_bytes  = Output(UInt(64.W))
        val write_latency_total= Output(UInt(64.W))
        val w_count_out        = Output(UInt(8.W))

        //====== 压力测试: 两个状态机分别计数 + 延迟统计 ======
        val aw_latency          = Output(UInt(32.W))  // AW状态机: 最近一次 issue->fire 等待周期
        val w_latency           = Output(UInt(32.W))  // W 状态机: 最近一次 突发首拍->last 传输周期
        val b_latency           = Output(UInt(32.W))  // WLAST fire -> matching B fire
        val write_latency       = Output(UInt(32.W))  // 最近一次写事务延迟 (b_fire - aw_fire)
        val write_latency_max   = Output(UInt(32.W))  // 写事务延迟最大值 (压力测试最坏延迟)
        val aw_cycles_total     = Output(UInt(32.W))  // AW 通道累计等待周期
        val w_cycles_total      = Output(UInt(32.W))  // W  通道累计传输周期
        val b_latency_total     = Output(UInt(64.W))

        // 压力测试辅助统计
        val aw_trans_count       = Output(UInt(64.W))
        val w_trans_count        = Output(UInt(64.W))
        val b_trans_count        = Output(UInt(64.W))
        val write_error_count    = Output(UInt(32.W))
        val inflight_count       = Output(UInt(8.W))
    })

    io.axi.init()

    val MaxInflight = 8

    //================ 两个状态机共用的时间基准 ================
    val cycle_count = RegInit(0.U(32.W))
    cycle_count := cycle_count + 1.U

    // 每轮测试开始时锁存 burst 长度，测试过程中 datasize 的变化不会破坏 AXI
    val burst_len_req = Mux(io.datasize > 63.U, 63.U, io.datasize)
    val burst_len     = RegInit(0.U(8.W))
    val burst_beats   = burst_len + 1.U
    val burst_bytes   = (burst_beats << 6).asUInt

    //================ FSM 寄存器 ================
    val aw_idle :: aw_issue :: Nil = Enum(2)
    val aw_state       = RegInit(aw_idle)
    val aw_addr        = RegInit(0.U(64.W))
    val aw_start_cycle = RegInit(0.U(32.W))

    val w_idle :: w_data :: Nil = Enum(2)
    val w_state       = RegInit(w_idle)
    val w_count       = RegInit(0.U(8.W))
    val w_start_cycle = RegInit(0.U(32.W))

    // run_active 只控制是否创建新事务 enable 拉低后，已经创建的事务仍会排空
    val run_active = RegInit(false.B)
    val is_last_w_beat = w_count === burst_len

    // issued_count 是已经同时分配给 AW/W 两个状态机的事务数量
    // AW 和 W 各自按顺序消费同一批事务，因此不会多发或少发某个 W 突发
    val issued_count = RegInit(0.U(64.W))
    val aw_done_count = RegInit(0.U(64.W))
    val w_done_count  = RegInit(0.U(64.W))
    val b_done_count  = RegInit(0.U(64.W))
    val active_count  = RegInit(0.U(4.W))


    //================ AW 时间戳 FIFO ================
    // 本模块固定使用 AWID=0。AXI 要求同一 ID 的 B 响应保持事务顺序，因此：
    // 1. aw_cycle_fifo 在 AW fire 时保存时间戳，在对应 B fire 时弹出，
    //    用于计算完整写事务延迟：AW fire -> B fire。
    // 2. wlast_cycle_fifo 在 WLAST fire 时保存时间戳，在对应 B fire 时弹出，
    //    用于计算写响应阶段延迟：WLAST fire -> B fire。
    // 两个 FIFO 的深度均等于最大在途事务数。BREADY 只有在两个 FIFO 均有
    // 队头时间戳时才拉高，避免 B 响应与 AW/WLAST 时间戳错配。
    val aw_cycle_fifo = Module(new Queue(UInt(32.W), MaxInflight))
    val wlast_cycle_fifo = Module(new Queue(UInt(32.W), MaxInflight))

    //================ 统计寄存器 ================
    val total_bytes            = RegInit(0.U(64.W))
    val write_latency_total_reg= RegInit(0.U(64.W))
    val aw_cycles_total_reg    = RegInit(0.U(32.W))
    val w_cycles_total_reg     = RegInit(0.U(32.W))
    val aw_latency_reg         = RegInit(0.U(32.W))
    val w_latency_reg          = RegInit(0.U(32.W))
    val b_latency_reg       = RegInit(0.U(32.W))
    val write_latency_reg      = RegInit(0.U(32.W))
    val write_latency_max_reg  = RegInit(0.U(32.W))
    val write_error_count_reg  = RegInit(0.U(32.W))
    val b_latency_total_reg = RegInit(0.U(64.W))

    //================ 输出连接 ================
    io.total_write_bytes  := total_bytes
    io.write_latency_total:= write_latency_total_reg
    io.w_count_out        := w_count
    io.aw_latency         := aw_latency_reg
    io.w_latency          := w_latency_reg
    io.b_latency          := b_latency_reg
    io.write_latency      := write_latency_reg
    io.write_latency_max  := write_latency_max_reg
    io.aw_cycles_total    := aw_cycles_total_reg
    io.w_cycles_total     := w_cycles_total_reg
    io.b_latency_total    := b_latency_total_reg
    io.aw_trans_count      := aw_done_count
    io.w_trans_count       := w_done_count
    io.b_trans_count       := b_done_count
    io.write_error_count   := write_error_count_reg
    io.inflight_count      := active_count

    //================ AXI 默认值和握手 ================
    io.axi.aw.valid      := false.B
    io.axi.aw.bits.id    := 0.U       // 固定 ID，保证 B 响应顺序与 AW 顺序一致
    io.axi.aw.bits.addr  := aw_addr
    io.axi.aw.bits.len   := burst_len
    io.axi.aw.bits.size  := 6.U       // 512 bit = 64 byte
    io.axi.aw.bits.burst := 1.U       // INCR

    io.axi.w.valid       := false.B
    io.axi.w.bits.data   := "h12345678".U
    io.axi.w.bits.strb   := "hffffffffffffffff".U
    io.axi.w.bits.last   := false.B

    // 只有同一事务的 AW 与 WLAST 时间戳均已入队时，才接收 B 响应。
    io.axi.b.ready := aw_cycle_fifo.io.deq.valid && wlast_cycle_fifo.io.deq.valid

    // AW 时间戳 FIFO 有空间时才允许 AW 握手，防止时间戳丢失。
    io.axi.aw.valid := (aw_state === aw_issue) && aw_cycle_fifo.io.enq.ready

    val aw_fire      = io.axi.aw.valid && io.axi.aw.ready
    val w_fire       = io.axi.w.valid  && io.axi.w.ready
    val b_fire       = io.axi.b.valid  && io.axi.b.ready

    // active_count 限制整个测试发生器最多保留 8 个尚未收到 B 的事务
    // 每周期最多创建一笔事务；时间戳 FIFO 在 AW fire 时才写入。
    val create_txn = run_active && io.enable &&
        (active_count < MaxInflight.U)

    aw_cycle_fifo.io.enq.valid := aw_fire
    aw_cycle_fifo.io.enq.bits  := cycle_count
    aw_cycle_fifo.io.deq.ready := b_fire

    val wlast_fire = w_fire && io.axi.w.bits.last.asBool
    wlast_cycle_fifo.io.enq.valid := wlast_fire
    wlast_cycle_fifo.io.enq.bits  := cycle_count
    wlast_cycle_fifo.io.deq.ready := b_fire

    switch(Cat(create_txn, b_fire)) {
        is("b10".U) { active_count := active_count + 1.U }
        is("b01".U) { active_count := active_count - 1.U }
        is("b11".U) { active_count := active_count }
    }

    when(create_txn) {
        issued_count := issued_count + 1.U
    }

    //================ FSM1: AW 状态机 ================
    switch(aw_state) {
        is(aw_idle) {
            // create_txn 在本周期创建事务，下一周期即可拉高 AWVALID
            when((aw_done_count < issued_count) || create_txn) {
                aw_start_cycle := cycle_count + 1.U
                aw_state := aw_issue
            }
        }
        is(aw_issue) {
            when(aw_fire) {
                aw_latency_reg      := cycle_count - aw_start_cycle + 1.U
                aw_cycles_total_reg := aw_cycles_total_reg + (cycle_count - aw_start_cycle + 1.U)
                aw_addr := aw_addr + burst_bytes
                aw_done_count := aw_done_count + 1.U

                // 已经有下一笔事务时保持在aw_issue，AW 通道可以无气泡连续发送
                when(((aw_done_count + 1.U) < issued_count) || create_txn) {
                    aw_start_cycle := cycle_count + 1.U
                    aw_state := aw_issue
                }.otherwise {
                    aw_state := aw_idle
                }
            }
        }
    }

    //================ FSM2: W 状态机 ================
    switch(w_state) {
        is(w_idle) {
            when((w_done_count < issued_count) || create_txn) {
                w_count := 0.U
                w_start_cycle := cycle_count + 1.U
                w_state := w_data
            }
        }
        is(w_data) {
            io.axi.w.valid := !is_last_w_beat || wlast_cycle_fifo.io.enq.ready
            io.axi.w.bits.last := is_last_w_beat
            when(w_fire) {
                when(is_last_w_beat) {
                    w_latency_reg      := cycle_count - w_start_cycle + 1.U
                    w_cycles_total_reg := w_cycles_total_reg + (cycle_count - w_start_cycle + 1.U)
                    w_done_count := w_done_count + 1.U
                    w_count := 0.U

                    // 有下一笔事务时，下一周期直接发送它的第一拍
                    when(((w_done_count + 1.U) < issued_count) || create_txn) {
                        w_start_cycle := cycle_count + 1.U
                        w_state := w_data
                    }.otherwise {
                        w_state := w_idle
                    }
                }.otherwise {
                    w_count := w_count + 1.U
                }
            }
        }
    }

    //================ B 响应和延迟统计 ================
    val aw_to_b_latency = cycle_count - aw_cycle_fifo.io.deq.bits
    val wlast_to_b_latency = cycle_count - wlast_cycle_fifo.io.deq.bits

    when(b_fire) {
        write_latency_reg := aw_to_b_latency
        b_latency_reg     := wlast_to_b_latency

        when(aw_to_b_latency > write_latency_max_reg) {
            write_latency_max_reg := aw_to_b_latency
        }

        write_latency_total_reg   := write_latency_total_reg + aw_to_b_latency.pad(64)
        b_latency_total_reg     := b_latency_total_reg + wlast_to_b_latency.pad(64)
        b_done_count           := b_done_count + 1.U

        when(io.axi.b.bits.resp === 0.U) {
            total_bytes := total_bytes + burst_bytes
        }.otherwise {
            write_error_count_reg := write_error_count_reg + 1.U
        }
    }

    //================ 测试轮次控制 ================
    // enable 拉低：停止创建新事务，AW/W/B 自动完成已经创建的事务
    // 结果保持不变，直到下一轮测试真正启动时再清零
    when(run_active && !io.enable) {
        run_active := false.B
    }

    val start_run = !run_active && io.enable && (active_count === 0.U)
    when(start_run) {
        run_active := true.B
        burst_len := burst_len_req

        issued_count := 0.U
        aw_done_count := 0.U
        w_done_count  := 0.U
        b_done_count  := 0.U
        aw_addr       := 0.U
        w_count       := 0.U
        aw_state      := aw_idle
        w_state       := w_idle

        total_bytes            := 0.U
        write_latency_total_reg:= 0.U
        b_latency_total_reg     := 0.U
        aw_cycles_total_reg    := 0.U
        w_cycles_total_reg     := 0.U
        aw_latency_reg         := 0.U
        w_latency_reg          := 0.U
        b_latency_reg           := 0.U
        write_latency_reg      := 0.U
        write_latency_max_reg  := 0.U
        write_error_count_reg  := 0.U
    }

}

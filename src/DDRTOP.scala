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

class DDRTOP extends RawModule {
    /////////ddr0 input clock
    // val ddr0_sys_300M_p=IO(Input(Clock()))   
    // val ddr0_sys_300M_n=IO(Input(Clock()))
    val ddr4_reset_gate = IO(Output(Bool()))                    
    val ddr_pin     = IO(new DDRPin())
    ///////////ddr0 PHY interface  
    // val sysClk =  IBUFDS(ddr_pin.ddr0_sys_300M_p, ddr_pin.ddr0_sys_300M_n)
    // val myclk=BUFG(sysClk)
    // val ilaclock=BUFG(myclk)
    val DDR0 = Module(new DDR_DRIVER(ENABLE_AXI_CTRL		=true))
    DDR0.getTCL();
    ddr4_reset_gate := DDR0.io.ddr4_reset_gate 
    //val testFSM = withClockAndReset(sysClk, false.B){Module(new(ddrFSM))}
    val rst=Wire(Bool())
    val clk=Wire(Clock())
    clk:=DDR0.io.user_clk
    rst:=DDR0.io.user_rst.asBool

    /*			DDR0 INTERFACE		*/
    val axi         = Wire(Flipped(new AXI(64,512,4,0,8)) )
    // axi.init();
    val axi_ctrl    = Wire(Flipped(new AXI(32,32,0,0,0)))
    axi_ctrl.init();
    // axi init
    // ToZero(axi.aw.bits)
    // ToZero(axi.w.bits)
    // ToZero(axi.ar.bits)
    // ToZero(axi.r.bits)
    // ToZero(axi.b.bits)
    //  axi_ctrl init
    ToZero(axi_ctrl.aw.bits)
    ToZero(axi_ctrl.w.bits)
    ToZero(axi_ctrl.ar.bits)
    ToZero(axi_ctrl.r.bits)
    ToZero(axi_ctrl.b.bits)
    axi_ctrl.aw.valid       :=0.U
    axi_ctrl.w.valid             :=0.U
    axi_ctrl.b.ready             :=1.U
    axi_ctrl.ar.valid            :=0.U
    axi_ctrl.r.ready             :=1.U

    /////   ILA


    ///
    DDR0.io.ddrpin<>ddr_pin
    axi<>DDR0.io.axi
    axi_ctrl<>DDR0.io.axi_ctrl.get

   //AXI write benchmark
   val write_test = withClockAndReset(clk,rst){
        Module(new ddrSeqWriteTop())
    }

    // val read_test = withClockAndReset(clk, rst.asBool) {
    //     Module(new ddrSeqReadTop(34, 8))
    // }


    write_test.io.axi <> axi
    // read_test.io.axi <> axi
/////////////////////
    val enable=Wire(Bool())
    val datasize=Wire(UInt(8.W))

    write_test.io.enable := enable
    write_test.io.datasize := datasize
    // read_test.io.enable  := enable
    // read_test.io.datasize:=datasize

    //write&read test
    // withClockAndReset(clk,false.B)
    // {
    //     val idle :: write_aw :: write_data :: write_resp :: read_ar :: read_data :: Nil = Enum(6)
    //     val state=RegInit(idle)
    //     val cycle_count=RegInit(0.U(32.W))
    //     val trans_id = RegInit(0.U(4.W))
    //     val w_count = RegInit(0.U(8.W))
    //     val r_count = RegInit(0.U(8.W))
    //     //intermediate reg variable
    //     val write_start_cycle = RegInit(0.U(32.W))
    //     val read_start_cycle  = RegInit(0.U(32.W))
    //     val write_cycles_total_reg = RegInit(0.U(32.W))
    //     val read_cycles_total_reg  = RegInit(0.U(32.W))
    //     val total_write_bytes_reg = RegInit(0.U(64.W))
    //     val total_read_bytes_reg  = RegInit(0.U(64.W))
    //     cycle_count := cycle_count + 1.U
    //     //axi.aw.bits.id := trans_id
    //     // default
    //     axi.aw.valid:=0.U
    //     axi.w.valid:=0.U
    //     axi.ar.valid:=0.U
    //     axi.b.ready:=0.U
    //     axi.r.ready:=0.U
        
    //     switch(state){
    //         is(idle){
    //         axi.b.ready :=1.U 
    //         when(enable)
    //         {
    //             state:=write_aw
    //         }
    //         .otherwise{
    //             state := idle
    //         }            
    //     }
    //     is(write_aw){
    //         axi.aw.valid:=1.U
    //         axi.aw.bits.id := trans_id
    //         axi.aw.bits.addr:=trans_id * ((datasize + 1.U) * 64.U)
    //         axi.aw.bits.len:=datasize
    //         axi.aw.bits.size:=6.U 
    //         axi.aw.bits.burst:=1.U
    //         when(axi.aw.ready){
    //             write_start_cycle := cycle_count
    //             state:=write_data
    //             w_count := 0.U
    //         }
    //     }
    //     is(write_data){
    //         axi.w.valid:=1.U
    //         axi.w.bits.data:=0x12345678.U
    //         axi.w.bits.strb:="hffffffffffffffff".U
    //         when(axi.w.ready){
    //             when(w_count===datasize){
    //             w_count:=0.U
    //             axi.w.bits.last:=1.U
    //             state:=write_resp
    //         }.otherwise{
    //             w_count:=w_count+1.U
    //             }
    //         }
    //     }
    //     is(write_resp){
    //         axi.b.ready := 1.U
    //         when(axi.b.valid){
    //             //b_id need to match with aw_id
    //             write_cycles_total_reg := cycle_count - write_start_cycle
    //             total_write_bytes_reg :=total_write_bytes_reg+((datasize+1.U)*64.U)
    //             state:=read_ar
    //         }
    //     }
    //     is(read_ar){
    //           axi.ar.valid:=1.U
    //           axi.ar.bits.id := trans_id
    //           axi.ar.bits.addr:=trans_id * ((datasize + 1.U) * 64.U)
    //           axi.ar.bits.len:=datasize
    //           axi.ar.bits.size:=6.U
    //           axi.ar.bits.burst:=1.U
    //           when(axi.ar.ready){
    //             read_start_cycle:=cycle_count
    //             state:=read_data
    //             r_count := 0.U
    //            }
    //       }

    //       is(read_data){
    //         //donot increase trans_id before use in addr  
    //           axi.r.ready:=1.U
    //           //read frequency controlled by r_count,r.bits.last controlled by slave
    //           when(axi.r.valid) {
    //                 r_count := r_count+1.U
    //                 when(r_count === datasize){
    //                     r_count := 0.U                        
    //                     read_cycles_total_reg := cycle_count - read_start_cycle
    //                     trans_id := trans_id + 1.U
    //                     total_read_bytes_reg :=total_read_bytes_reg+((datasize+1.U)*64.U)
    //                     state := idle
    //                 }
    //             }.otherwise{
    //                 state := read_data
    //             }
    //         }
    //     }
    //     write_cycles_total:= write_cycles_total_reg
    //     read_cycles_total := read_cycles_total_reg
    //     total_write_bytes  := total_write_bytes_reg
    //     total_read_bytes   := total_read_bytes_reg 
    // }

    class vio_nx(seq:Seq[Data]) extends BaseVIO(seq)	  
  	val nx = Module(new vio_nx(Seq(	
		enable,
    datasize
  	)))
  	nx.connect(clk)

    
    class ila_tx(seq:Seq[Data]) extends BaseILA(seq)	  
  	val tx = Module(new ila_tx(Seq(	
		axi.aw.ready,axi.aw.valid,axi.aw.bits.addr,axi.aw.bits.id,axi.aw.bits.len,
    axi.w.valid,axi.w.ready,axi.w.bits.last,write_test.io.w_count_out,
    axi.b.ready,axi.b.valid,axi.b.bits.id,axi.b.bits.resp,

    //throughput and latency
		write_test.io.total_write_bytes,
    write_test.io.write_latency_total,
    //transaction pressure and matching 
    //avg_latency = write_latency_total / b_trans_count caculate by yourself
    write_test.io.inflight_count,
    write_test.io.aw_trans_count,
    write_test.io.w_trans_count,
    write_test.io.b_trans_count,
    write_test.io.write_error_count,
    //latency between AW fire and B fire   
    write_test.io.aw_latency,
    write_test.io.w_latency,
    write_test.io.b_latency,
    write_test.io.write_latency,
    write_test.io.write_latency_max,
   // Accumulated latency for calculating averages
    write_test.io.aw_cycles_total,
    write_test.io.w_cycles_total,
    write_test.io.b_latency_total
          )))
        tx.connect(clk)

    // class ila_tx(seq:Seq[Data]) extends BaseILA(seq)	  
  	// val tx = Module(new ila_tx(Seq(	
		// axi.ar.valid,axi.ar.ready,axi.ar.bits.addr,axi.ar.bits.id,axi.ar.bits.len,
    // axi.r.valid,axi.r.ready,axi.r.bits.last,
    // read_test.io.r_beats,
    // read_test.io.total_read_bytes,read_test.io.active_cycles,
    // read_test.io.last_latency,read_test.io.latency_sum,
    // read_test.io.issued_bursts,read_test.io.done_bursts,
    // read_test.io.outstanding
    //     )))
    //     tx.connect(clk)
} 

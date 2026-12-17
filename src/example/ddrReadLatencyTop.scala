package ddr

import chisel3._
import chisel3.util._
import javax.swing.InputMap
import common._
import common.storage._
import common.axi._
import common.ToZero
import chisel3.experimental.{DataMirror, requireIsChiselType,Analog}

class DDRReadLatencyTop extends RawModule {                  
    val ddr_pin     = IO(new DDRPin())
    val ddr4_reset_gate = IO(Output(Bool()))

    val DDR0 = Module(new DDR_DRIVER(ENABLE_AXI_CTRL		=false))
    DDR0.getTCL();
    //val testFSM = withClockAndReset(sysClk, false.B){Module(new(ddrFSM))}
    ddr4_reset_gate := DDR0.io.ddr4_reset_gate
    val rst=Wire(Bool())
    val clk=Wire(Clock())

    clk:=DDR0.io.user_clk
    rst:=DDR0.io.user_rst.asBool
//     /*			DDR0 INTERFACE		*/
    val axi         = Wire(Flipped(new AXI(64,512,4,0,8)) )
    axi.init();
    // axi init
    ToZero(axi.aw.bits)
    ToZero(axi.w.bits)
    ToZero(axi.ar.bits)
    // ToZero(axi.r.bits)
    // ToZero(axi.b.bits)

    DDR0.io.ddrpin<>ddr_pin
    axi<>DDR0.io.axi
///////////////////////
    val enable=Wire(Bool())
    val datasize=Wire(UInt(8.W))
    val start_addr = Wire(UInt(34.W))

    //registers
    val idle :: send_ar :: wait_r :: finish :: Nil = Enum(4)

    val state = withClockAndReset(clk, rst) { RegInit(idle) }
    val cycle_count = withClockAndReset(clk, rst) { RegInit(0.U(32.W)) }
    val start_cycle = withClockAndReset(clk, rst) { RegInit(0.U(32.W)) }
    val end_cycle = withClockAndReset(clk, rst) { RegInit(0.U(32.W)) }
    val latency = withClockAndReset(clk, rst) { RegInit(0.U(32.W)) }
    val read_addr = withClockAndReset(clk, rst) { RegInit(0.U(34.W)) }
    val read_count = withClockAndReset(clk, rst) { RegInit(0.U(32.W)) }

    withClockAndReset(clk,rst)
    {
        cycle_count := cycle_count + 1.U

        axi.aw.valid := 0.U
        axi.w.valid  := 0.U
        axi.b.ready  := 1.U

        axi.ar.valid := 0.U
        axi.r.ready  := 0.U
        switch(state){
            is(idle)
            {
                when(enable)
                {
                    read_addr := start_addr
                    state:=send_ar
                }
            }
        is(send_ar){
          
          axi.ar.valid := 1.U
          //// ar info
          axi.ar.bits.id:=read_count(3, 0)
          axi.ar.bits.addr:=read_addr
          axi.ar.bits.len:=datasize
          axi.ar.bits.size:=6.U
          axi.ar.bits.burst:=1.U

          when(axi.ar.valid && axi.ar.ready)
          {
            start_cycle := cycle_count
            state := wait_r
          }
        }

        is(wait_r){
            axi.r.ready := 1.U
            when(axi.r.valid && axi.r.ready && axi.r.bits.last.asBool)
            {
                end_cycle := cycle_count
                latency := cycle_count - start_cycle
                read_count := read_count + 1.U
                // <<6=*64
                read_addr := read_addr + ((datasize + 1.U) << 6)
                state := finish
            }

        }
        is(finish){
            when(enable){
                state := send_ar
            }.otherwise{
                state := idle
            }
        }
        }
    
    }

    class vio_nx(seq:Seq[Data]) extends BaseVIO(seq)	  
  	val nx = Module(new vio_nx(Seq(	
		enable,start_addr,datasize
  	)))
  	nx.connect(clk)

    
    class ila_tx(seq:Seq[Data]) extends BaseILA(seq)	  
  	val tx = Module(new ila_tx(Seq(	
        axi,latency,read_addr
  	)))
  	tx.connect(clk)
} 

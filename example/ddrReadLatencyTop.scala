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
    val ddr_pin     = IO(new DDRPin())
    val sysClk =  IBUFDS(ddr_pin.ddr0_sys_100M_p,ddr_pin.ddr0_sys_100M_n)
    val myclk=BUFG(sysClk)
    val ilaclock=BUFG(myclk)
    val DDR0 = Module(new DDR_DRIVER(ENABLE_AXI_CTRL		=false))
    DDR0.getTCL();
    //val testFSM = withClockAndReset(sysClk, false.B){Module(new(ddrFSM))}
    val rst=Wire(UInt(1.W))
    val clk=Wire(Clock())

    /*			DDR0 INTERFACE		*/
    val axi         = Wire(Flipped(new AXI(34,512,4,0,8)) )
    axi.init();
    //val axi_ctrl    = Wire(Flipped(new AXI(32,32,0,0,0)))
    //axi_ctrl.init();
    /// axi init
    ToZero(axi.aw.bits)
    ToZero(axi.w.bits)
    ToZero(axi.ar.bits)
    ToZero(axi.r.bits)
    ToZero(axi.b.bits)
    DDR0.io.ddrpin<>ddr_pin
    clk:=DDR0.io.user_clk
    rst:=DDR0.io.user_rst
    axi<>DDR0.io.axi
    val add_array=Wire(Vec(1024, UInt(34.W)))//((scala.util.Random.nextInt(256)).U(34.W))))
    for(i<-0 until 1024)
    {
        add_array(i):=(scala.util.Random.nextInt(1000000)).U(34.W)
    }
///////////////////////
    var enable=Wire(Bool())
    var timestart=Wire(Bool())
    var timeend=Wire(Bool())
    timestart:=0.U
    timeend:=0.U
    //var start_addr=Wire(0.U(34.W))
    var datasize=Wire(UInt(8.W))
    var totalsize=Wire(UInt(32.W))
    
    var reg1=withClockAndReset(clk, false.B){RegInit(0.U(512.W))}
    var reg2=withClockAndReset(clk, false.B){RegInit(0.U(512.W))}
    withClockAndReset(clk,false.B)
    {
        var time=RegInit(0.U(512.W))
        time:=time+1.U
        switch(timestart)
        {
            is(true.B){
                reg1:=time
            }
        }
        switch(timeend)
        {
            is(true.B){
                reg2:=time
            }
        }
    }
    
    // var write_start=Wire(0.U(1.W))
    // var write_end=Wire(0.U(1.W))
    withClockAndReset(clk,false.B)
    {
        val read0 :: read1 :: read2:: write0 :: write1 :: write2 :: write3 ::Nil = Enum(7)
        val state=RegInit(read0)
        val nowsize=RegInit(0.U(32.W))
        var read_ad=RegInit(0.U(32.W))
        var read_waite=RegInit(0.U(32.W))
        var awaddr_count=RegInit(0.U(32.W))
        var cycle_count=RegInit(0.U(32.W))
        var ccount=RegInit(0.U(32.W))
        switch(state){
            is(read0)
            {
                timestart:=1.U
                nowsize:=0.U
                axi.ar.valid:=0.U
                axi.r.ready:=1.U
                when(enable)
                {
                
                    state:=read1
                }
                .otherwise{
                    state:=read0
                }   
            }
        is(read1){
          
          timestart:=0.U
          //// ar info
        
          axi.ar.bits.addr:=(64.U)*datasize//(512.U)*add_array(cycle_count%1024.U)//read_ad//(64.U)*cycle_count
          //read_ad:=64.U
          axi.ar.bits.len:=0.U
          axi.ar.bits.size:=6.U
          axi.ar.bits.burst:=1.U
          axi.ar.bits.id:=7.U
          axi.r.ready:=1.U
          axi.ar.valid:=1.U
          read_waite:=0.U
 //           when(nowsize>=totalsize){
                state:=write0
            //     timeend:=1.U
            // } 
        //   .elsewhen(axi.ar.ready){
        //         read_ad:=read_ad+64.U*datasize
        //         cycle_count:=cycle_count+1.U
        //         nowsize:=nowsize+datasize
        //     } 
        }
        is(write0){
            timeend:=0.U
            axi.ar.valid:=0.U
            axi.r.ready:=1.U
        }
        }
    
    }

    class vio_nx(seq:Seq[Data]) extends BaseVIO(seq)	  
  	val nx = Module(new vio_nx(Seq(	
		enable,datasize,totalsize
  	)))
  	nx.connect(clk)

    
    class ila_tx(seq:Seq[Data]) extends BaseILA(seq)	  
  	val tx = Module(new ila_tx(Seq(	
		axi,reg1,reg2
  	)))
  	tx.connect(clk)
} 
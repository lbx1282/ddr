set_property PACKAGE_PIN AW20 [get_ports ddr1_sys_300M_p]
set_property PACKAGE_PIN AW19 [get_ports ddr1_sys_300M_n]
set_property IOSTANDARD  DIFF_SSTL12 [get_ports ddr1_sys_300M_p]
set_property IOSTANDARD  DIFF_SSTL12 [get_ports ddr1_sys_300M_n]

create_clock -name ddr1_sys_clock -period 3.33 [get_ports ddr1_sys_300M_p]
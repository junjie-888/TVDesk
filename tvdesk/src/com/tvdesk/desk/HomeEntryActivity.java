package com.tvdesk.desk;

/**
 * 主屏幕入口（只在 manifest 中声明 MAIN + HOME，不带 LAUNCHER）。
 *
 * 为什么要单独一个 Activity：
 * v1.2 时把 HOME 和 LAUNCHER 写在同一个 intent-filter 里，TCL 固件会拒绝安装
 * （报 INSTALL_PARSE_FAILED_INCONSISTENT_CERTIFICATES）。拆成独立的 Activity 后，
 * 系统「主屏幕切换列表」能枚举到本应用，而 LAUNCHER 入口保持干净。
 *
 * 界面逻辑完全继承 HomeActivity，没有任何重复代码。
 */
public class HomeEntryActivity extends HomeActivity {
}

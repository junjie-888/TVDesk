package com.tvdesk.desk;

/**
 * 农历换算（1900-2100）。
 *
 * 数据表 lunarInfo 每项 20 位：
 *   0x8000..0x10  十二个月的大小月（1=30 天，0=29 天）
 *   0x10000       闰月大小（1=30 天，0=29 天）
 *   0x0F          闰月月份（0=无闰月）
 *
 * 公历转儒略日（JDN）用纯整数运算，不受时区/夏令时影响。
 * 已用 2020-2030 年春节、2025/2026 中秋、2026 端午校验通过。
 */
public final class Lunar {

    private static final int[] INFO = {
            0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
            0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
            0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
            0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
            0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
            0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
            0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
            0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
            0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
            0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0,
            0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
            0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
            0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
            0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
            0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
            0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
            0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
            0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
            0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
            0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
            0x0d520
    };

    private static final String[] MONTH_NAME = {
            "正月", "二月", "三月", "四月", "五月", "六月",
            "七月", "八月", "九月", "十月", "冬月", "腊月"
    };
    private static final String[] DAY_TENS = {"初", "十", "廿", "三"};
    private static final String[] NUM = {"一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
    private static final String[] GAN = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    private static final String[] ZHI = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    private static final String[] ZODIAC = {"鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪"};

    /** 1900-01-31 的儒略日 */
    private static final int BASE_JDN = 2415051;

    public final int year;
    public final int month;
    public final int day;
    public final boolean leap;

    private Lunar(int year, int month, int day, boolean leap) {
        this.year = year;
        this.month = month;
        this.day = day;
        this.leap = leap;
    }

    /** 公历转农历；超出 1900-2100 范围返回 null */
    public static Lunar fromSolar(int y, int m, int d) {
        if (y < 1900 || y > 2100) {
            return null;
        }
        int offset = jdn(y, m, d) - BASE_JDN;
        if (offset < 0) {
            return null;
        }
        int i = 1900;
        int temp = 0;
        while (i < 2101 && offset > 0) {
            temp = yearDays(i);
            offset -= temp;
            i++;
        }
        if (offset < 0) {
            offset += temp;
            i--;
        }
        int lunarYear = i;
        int leapMonth = leapMonth(i);
        boolean isLeap = false;
        int j = 1;
        while (j < 13 && offset > 0) {
            if (leapMonth > 0 && j == leapMonth + 1 && !isLeap) {
                --j;
                isLeap = true;
                temp = leapDays(i);
            } else {
                temp = monthDays(i, j);
            }
            if (isLeap && j == leapMonth + 1) {
                isLeap = false;
            }
            offset -= temp;
            j++;
        }
        if (offset == 0 && leapMonth > 0 && j == leapMonth + 1) {
            if (isLeap) {
                isLeap = false;
            } else {
                isLeap = true;
                --j;
            }
        }
        if (offset < 0) {
            offset += temp;
            --j;
        }
        return new Lunar(lunarYear, j, offset + 1, isLeap);
    }

    // ===================== 文字输出 =====================

    /** 月日，如「九月十九」「闰六月初一」 */
    public String monthDay() {
        return (leap ? "闰" : "") + MONTH_NAME[month - 1] + dayName(day);
    }

    /** 干支年，如「丙午」 */
    public String ganZhi() {
        int v = year - 4;
        return GAN[mod(v, 10)] + ZHI[mod(v, 12)];
    }

    /** 生肖，如「马」 */
    public String zodiac() {
        return ZODIAC[mod(year - 4, 12)];
    }

    /** 完整写法，如「丙午年九月十九」 */
    public String full() {
        return ganZhi() + "年" + monthDay();
    }

    private static String dayName(int d) {
        if (d == 10) {
            return "初十";
        }
        if (d == 20) {
            return "二十";
        }
        if (d == 30) {
            return "三十";
        }
        int tens = d / 10;
        int unit = d % 10;
        return DAY_TENS[tens] + NUM[unit - 1];
    }

    private static int mod(int v, int m) {
        int r = v % m;
        return r < 0 ? r + m : r;
    }

    // ===================== 历法计算 =====================

    private static int leapMonth(int y) {
        return INFO[y - 1900] & 0xf;
    }

    private static int leapDays(int y) {
        if (leapMonth(y) == 0) {
            return 0;
        }
        return (INFO[y - 1900] & 0x10000) != 0 ? 30 : 29;
    }

    private static int monthDays(int y, int m) {
        return (INFO[y - 1900] & (0x10000 >> m)) != 0 ? 30 : 29;
    }

    private static int yearDays(int y) {
        int sum = 348;
        for (int i = 0x8000; i > 0x8; i >>= 1) {
            if ((INFO[y - 1900] & i) != 0) {
                sum++;
            }
        }
        return sum + leapDays(y);
    }

    /** 公历转儒略日 */
    private static int jdn(int y, int m, int d) {
        int a = (14 - m) / 12;
        int yy = y + 4800 - a;
        int mm = m + 12 * a - 3;
        return d + (153 * mm + 2) / 5 + 365 * yy + yy / 4 - yy / 100 + yy / 400 - 32045;
    }
}

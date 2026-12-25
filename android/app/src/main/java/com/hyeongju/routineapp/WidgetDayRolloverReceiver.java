package com.hyeongju.routineapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// 자정 알람, 시간·시간대 변경, 재부팅, 앱 업데이트 때 위젯을 새 날짜로 넘김
// (WidgetDayRollover 참고, 2026-11-17 추가). 재부팅·앱 업데이트 때는 지워진
// 근무 알람도 다시 예약함(2026-12-26, ShiftAlarmScheduler.restoreSaved 참고).
public class WidgetDayRolloverReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
            || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            // 알람을 먼저 다시 검 — 위젯 쪽에 문제가 생겨도 알람은 살아 있어야 함
            ShiftAlarmScheduler.restoreSaved(context, System.currentTimeMillis());
        }
        WidgetDayRollover.rollover(context);
    }
}

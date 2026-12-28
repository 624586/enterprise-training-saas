package com.saas.push.domain;

/**
 * 推送任务与明细状态常量。
 */
public final class PushStatus {

    private PushStatus() {
    }

    public static final int PENDING = 0;
    public static final int RUNNING = 1;
    public static final int COMPLETED = 2;
    public static final int FAILED = 3;
    public static final int WITHDRAWN = 4;
    public static final int PAUSED = 5;

    public static final int DETAIL_PENDING = 0;
    public static final int DETAIL_SUCCESS = 1;
    public static final int DETAIL_FAIL = 2;
    public static final int DETAIL_WITHDRAWN = 3;
}

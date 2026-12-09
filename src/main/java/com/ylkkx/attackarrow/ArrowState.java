package com.ylkkx.attackarrow;

public interface ArrowState {

    /** @return 该箭是否已插地。 */
    boolean attackarrow$inGround();

    /** 受击抖动计时（tick）。 */
    void attackarrow$setShake(int ticks);
}

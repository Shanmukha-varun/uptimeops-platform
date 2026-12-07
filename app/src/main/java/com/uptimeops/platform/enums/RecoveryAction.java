
package com.uptimeops.platform.enums;

public enum RecoveryAction {

    RESTART_POD,
    RESTART_DEPLOYMENT,
    ROLLBACK_DEPLOYMENT,
    SCALE_DEPLOYMENT,
    KUBERNETES_SELF_HEALING,
    MANUAL_INTERVENTION

}


package com.uptimeops.platform.enums;

public enum IncidentType {

    HEALTH_CHECK_FAILED,
    CONNECTION_TIMEOUT,
    CONNECTION_FAILED,
    CRASH_LOOP_BACKOFF,
    IMAGE_PULL_BACKOFF,
    OOM_KILLED,
    POD_UNAVAILABLE,
    DEPLOYMENT_FAILED,
    UNKNOWN

}

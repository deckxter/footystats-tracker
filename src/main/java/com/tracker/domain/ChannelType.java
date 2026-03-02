package com.tracker.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Supported notification channels")
public enum ChannelType {
    TELEGRAM,
    EMAIL
}

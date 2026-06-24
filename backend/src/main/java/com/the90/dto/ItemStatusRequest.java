package com.the90.dto;

import com.the90.entity.ItemStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ItemStatusRequest {
    private ItemStatus status;
}

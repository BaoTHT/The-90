package com.the90.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "restaurant_tables")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RestaurantTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "table_number", unique = true, nullable = false, length = 10)
    private String tableNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "table_status")
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Builder.Default
    private TableStatus status = TableStatus.EMPTY;

    @Column(name = "qr_token", unique = true, nullable = false, length = 64)
    private String qrToken;

    @Builder.Default
    private Integer capacity = 4;

    @Column(name = "position_x")
    @Builder.Default
    private Integer positionX = 0;

    @Column(name = "position_y")
    @Builder.Default
    private Integer positionY = 0;
}

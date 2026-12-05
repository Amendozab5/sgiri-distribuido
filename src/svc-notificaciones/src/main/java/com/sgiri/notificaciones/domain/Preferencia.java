package com.sgiri.notificaciones.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "preferencias")
@Getter
@Setter
@NoArgsConstructor
public class Preferencia {

    @Id
    private String userId;

    private boolean email = true;
    private boolean web = true;
    private String categories = "";
}

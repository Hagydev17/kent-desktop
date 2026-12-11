package com.hagydev.kentdesktop.model;

import java.math.BigDecimal;

/* Cuerpo para PATCH /credit/{id} y PATCH /payment/{id}: solo se puede cambiar el monto */
public record AmountRequest(BigDecimal amount) {}

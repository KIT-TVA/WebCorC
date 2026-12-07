package edu.kit.cbc.common.corc.cbcmodel;

import io.micronaut.serde.annotation.Serdeable;
import lombok.Getter;
import lombok.Setter;

@Serdeable
@Getter
@Setter
public class Predicate {
    private String id;
    private String name;
    private String signature;
    private String definition;
}

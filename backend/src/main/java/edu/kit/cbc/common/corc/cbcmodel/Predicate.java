package edu.kit.cbc.common.corc.cbcmodel;

import io.micronaut.serde.annotation.Serdeable;
import lombok.Getter;
import lombok.Setter;

@Serdeable
@Getter
@Setter
public class Predicate {
    private static final String SIGNATURE_ARGUMENT_DELIMITER = ",";

    private String id;
    private String name;
    private String signature;
    private String definition;

    public int getArgumentCount() {
        if (signature.replace(" ", "").contains(this.name + "()")) {
            return 0;
        } else {
            return this.signature.split(SIGNATURE_ARGUMENT_DELIMITER).length;
        }
    }
}

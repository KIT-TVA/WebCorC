package edu.kit.cbc.common.corc.cbcmodel;

import edu.kit.cbc.common.corc.codegeneration.Generatable;
import io.micronaut.serde.annotation.Serdeable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@Getter
@Setter
@NoArgsConstructor
@Serdeable
public class JavaVariable implements Generatable {
    private static final String TYPE_AND_NAME_SEPARATOR = " ";

    private String type;
    private String name;
    private JavaVariableKind kind;

    @Override
    public String toString() {
        return this.type + TYPE_AND_NAME_SEPARATOR + this.name + ";";
    }

    @Override
    public String generateCode() {
        return this.type + TYPE_AND_NAME_SEPARATOR + this.name + ";";
    }

    @Override
    public String generateCodeForProof() {
        return "";
    }
}

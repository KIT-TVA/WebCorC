package edu.kit.cbc.common.corc.parsing.java;

import java.nio.file.Path;
import java.util.List;

public record JavaClass(String name, List<JavaMethod> methods, Path position) {
}

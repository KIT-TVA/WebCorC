package edu.kit.cbc.common.corc.parsing.java;

import edu.kit.cbc.common.corc.cbcmodel.JavaVariable;
import java.util.List;

record JavaMethod(String name, List<JavaVariable> parameter) {
}

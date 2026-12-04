package com.deepakcaterers.api.menu.functiontype;

import com.deepakcaterers.api.menu.lookup.LookupEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Occasion of a function, e.g. જમણવાર / Meal, રિસેપ્શન / Reception, મામેરું. */
@Entity
@Table(name = "function_type")
public class FunctionType extends LookupEntity {
}

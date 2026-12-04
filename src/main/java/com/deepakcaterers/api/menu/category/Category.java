package com.deepakcaterers.api.menu.category;

import com.deepakcaterers.api.menu.lookup.LookupEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Menu category, e.g. સ્વીટ / Sweet, ફરસાણ / Farsan, મેન કોર્સ / Main Course. */
@Entity
@Table(name = "category")
public class Category extends LookupEntity {
}

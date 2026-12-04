package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.menu.lookup.LookupEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Group of raw materials, e.g. અનાજ અને કઠોળ / Grains & Pulses, મસાલા / Spices. */
@Entity
@Table(name = "material_group")
public class MaterialGroup extends LookupEntity {
}

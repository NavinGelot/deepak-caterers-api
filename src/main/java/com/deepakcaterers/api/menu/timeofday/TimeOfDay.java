package com.deepakcaterers.api.menu.timeofday;

import com.deepakcaterers.api.menu.lookup.LookupEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Time of a function: સવારે / Morning, બપોરે / Afternoon, સાંજે / Evening, રાત્રે / Night. */
@Entity
@Table(name = "time_of_day")
public class TimeOfDay extends LookupEntity {
}

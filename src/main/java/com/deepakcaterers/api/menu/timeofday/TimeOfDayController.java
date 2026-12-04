package com.deepakcaterers.api.menu.timeofday;

import com.deepakcaterers.api.menu.lookup.LookupController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/times-of-day")
public class TimeOfDayController extends LookupController<TimeOfDay> {

    public TimeOfDayController(TimeOfDayService service) {
        super(service);
    }
}

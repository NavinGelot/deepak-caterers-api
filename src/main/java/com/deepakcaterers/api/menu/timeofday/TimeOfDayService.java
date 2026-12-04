package com.deepakcaterers.api.menu.timeofday;

import com.deepakcaterers.api.menu.lookup.LookupService;
import org.springframework.stereotype.Service;

@Service
public class TimeOfDayService extends LookupService<TimeOfDay> {

    public TimeOfDayService(TimeOfDayRepository repository) {
        super(repository);
    }

    @Override
    protected TimeOfDay newEntity() {
        return new TimeOfDay();
    }
}

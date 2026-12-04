package com.deepakcaterers.api.menu.functiontype;

import com.deepakcaterers.api.menu.lookup.LookupService;
import com.deepakcaterers.api.order.MenuUsageRepository;
import org.springframework.stereotype.Service;

@Service
public class FunctionTypeService extends LookupService<FunctionType> {

    private final MenuUsageRepository usage;

    public FunctionTypeService(FunctionTypeRepository repository, MenuUsageRepository usage) {
        super(repository);
        this.usage = usage;
    }

    @Override
    protected FunctionType newEntity() {
        return new FunctionType();
    }

    /** Used on an order → can only be hidden. */
    @Override
    protected boolean isInUse(Long id) {
        return usage.functionTypeUsed(id);
    }
}

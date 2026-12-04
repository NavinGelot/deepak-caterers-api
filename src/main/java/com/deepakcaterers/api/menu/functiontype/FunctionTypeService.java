package com.deepakcaterers.api.menu.functiontype;

import com.deepakcaterers.api.menu.lookup.LookupService;
import org.springframework.stereotype.Service;

@Service
public class FunctionTypeService extends LookupService<FunctionType> {

    public FunctionTypeService(FunctionTypeRepository repository) {
        super(repository);
    }

    @Override
    protected FunctionType newEntity() {
        return new FunctionType();
    }
}

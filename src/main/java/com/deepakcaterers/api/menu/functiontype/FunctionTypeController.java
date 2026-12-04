package com.deepakcaterers.api.menu.functiontype;

import com.deepakcaterers.api.menu.lookup.LookupController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/function-types")
public class FunctionTypeController extends LookupController<FunctionType> {

    public FunctionTypeController(FunctionTypeService service) {
        super(service);
    }
}

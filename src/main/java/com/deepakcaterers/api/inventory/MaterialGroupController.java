package com.deepakcaterers.api.inventory;

import com.deepakcaterers.api.menu.lookup.LookupController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/material-groups")
public class MaterialGroupController extends LookupController<MaterialGroup> {

    public MaterialGroupController(MaterialGroupService service) {
        super(service);
    }
}

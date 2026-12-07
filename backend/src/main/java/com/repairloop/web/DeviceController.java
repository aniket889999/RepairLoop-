package com.repairloop.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.repairloop.security.CurrentUser;
import com.repairloop.service.DeviceService;
import com.repairloop.web.dto.CatalogDtos.DeviceCreate;
import com.repairloop.web.dto.CatalogDtos.DeviceDto;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/devices")
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer devices")
public class DeviceController {

    private final DeviceService devices;

    public DeviceController(DeviceService devices) {
        this.devices = devices;
    }

    @GetMapping
    public List<DeviceDto> mine() {
        return devices.mine(CurrentUser.get().userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceDto add(@Valid @RequestBody DeviceCreate in) {
        return devices.add(CurrentUser.get().userId(), in);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        devices.delete(CurrentUser.get().userId(), id);
    }
}

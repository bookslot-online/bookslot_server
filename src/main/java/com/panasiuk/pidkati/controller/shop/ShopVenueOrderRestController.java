package com.panasiuk.pidkati.controller.shop;

import com.panasiuk.pidkati.dto.shop.AddVenueOrderLineOptionRequestDTO;
import com.panasiuk.pidkati.dto.shop.AddVenueOrderLinesRequestDTO;
import com.panasiuk.pidkati.dto.shop.CreateVenueShopOrderRequestDTO;
import com.panasiuk.pidkati.dto.shop.ShopOrderDTO;
import com.panasiuk.pidkati.dto.shop.ShopOrderWorkflowEventDTO;
import com.panasiuk.pidkati.dto.shop.UpdateVenueOrderFulfillmentRequestDTO;
import com.panasiuk.pidkati.dto.shop.VenuePatchShopOrderDTO;
import com.panasiuk.pidkati.service.shop.ShopOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/shop/venue/orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('VENUE','ADMIN','SUPERADMIN')")
public class ShopVenueOrderRestController {

    private final ShopOrderService shopOrderService;

    @GetMapping
    public List<ShopOrderDTO> list(Authentication authentication) {
        return shopOrderService.listVenueOrders(authentication.getName());
    }

    @PostMapping
    public ShopOrderDTO create(
            @Valid @RequestBody CreateVenueShopOrderRequestDTO body,
            Authentication authentication) {
        return shopOrderService.createVenueOrder(body, authentication.getName());
    }

    @PostMapping("/{id}/lines")
    public ShopOrderDTO addLines(
            @PathVariable("id") String id,
            @Valid @RequestBody AddVenueOrderLinesRequestDTO body,
            Authentication authentication) {
        return shopOrderService.addLinesToVenueOrder(id, body, authentication.getName());
    }

    @PostMapping("/{id}/lines/{productId}/options")
    public ShopOrderDTO addLineOption(
            @PathVariable("id") String id,
            @PathVariable("productId") String productId,
            @Valid @RequestBody AddVenueOrderLineOptionRequestDTO body,
            Authentication authentication) {
        return shopOrderService.addOptionToVenueOrderLine(id, productId, body, authentication.getName());
    }

    @DeleteMapping("/{id}/lines/{lineIndex}")
    public ShopOrderDTO removeLine(
            @PathVariable("id") String id,
            @PathVariable("lineIndex") int lineIndex,
            Authentication authentication) {
        return shopOrderService.removeLineFromVenueOrder(id, lineIndex, authentication.getName());
    }

    @DeleteMapping("/{id}/lines/{productId}/options/{optionProductId}")
    public ShopOrderDTO removeLineOption(
            @PathVariable("id") String id,
            @PathVariable("productId") String productId,
            @PathVariable("optionProductId") String optionProductId,
            Authentication authentication) {
        return shopOrderService.removeOptionFromVenueOrderLine(id, productId, optionProductId, authentication.getName());
    }

    @PatchMapping("/{id}/fulfillment")
    public ShopOrderDTO updateFulfillment(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateVenueOrderFulfillmentRequestDTO body,
            Authentication authentication) {
        return shopOrderService.updateVenueOrderFulfillment(id, body, authentication.getName());
    }

    @PatchMapping("/{id}/status")
    public ShopOrderDTO patch(
            @PathVariable("id") String id,
            @RequestBody VenuePatchShopOrderDTO body,
            Authentication authentication) {
        return shopOrderService.patchVenueOrder(id, body, authentication.getName());
    }

    @PostMapping("/{id}/phone-confirmed")
    public ShopOrderDTO markPhoneConfirmed(
            @PathVariable("id") String id,
            Authentication authentication) {
        return shopOrderService.markVenueOrderPhoneConfirmed(id, authentication.getName());
    }

    @GetMapping("/{id}/workflow-events")
    public List<ShopOrderWorkflowEventDTO> workflowEvents(
            @PathVariable("id") String id,
            Authentication authentication) {
        return shopOrderService.listVenueOrderWorkflowEvents(id, authentication.getName());
    }
}

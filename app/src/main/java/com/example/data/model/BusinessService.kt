package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Servicio o complemento que ofrece UN negocio.
 * Antes todos los negocios compartían la lista fija de la barbería (BusinessCatalog);
 * ahora cada negocio tiene los suyos y su Cliente los administra.
 *
 * - [isAddon] = false -> servicio principal (ej. "Corte clásico", "Manicure").
 * - [isAddon] = true  -> complemento opcional (ej. "Lavado", "Bebida de cortesía").
 * - [code] se guarda en las citas (serviceId / selectedAddonIds). Para la barbería se conservan
 *   los códigos originales ("corte_clasico"...), así las citas que ya existían se siguen reconociendo.
 */
@Entity(
    tableName = "business_services",
    indices = [Index(value = ["businessId"])]
)
data class BusinessService(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val businessId: Long,
    val code: String = "svc_" + UUID.randomUUID().toString().take(8),
    val name: String,
    val description: String = "",
    val price: Double,
    val durationMinutes: Int, // para complementos: minutos extra
    val isAddon: Boolean = false,
    val sortOrder: Int = 0
) {
    fun toServiceOption(): ServiceOption = ServiceOption(
        id = code,
        nameEs = name,
        nameEn = name,
        basePrice = price,
        durationMinutes = durationMinutes,
        descriptionEs = description,
        descriptionEn = description
    )

    fun toAddonOption(): AddonOption = AddonOption(
        id = code,
        nameEs = name,
        nameEn = name,
        price = price,
        extraMinutes = durationMinutes
    )

    companion object {
        /** Servicios y complementos originales de la barbería, ahora como datos de ESE negocio. */
        fun barberiaDefaults(businessId: Long): List<BusinessService> =
            BusinessCatalog.defaultServices.mapIndexed { i, s ->
                BusinessService(
                    businessId = businessId, code = s.id, name = s.nameEs, description = s.descriptionEs,
                    price = s.basePrice, durationMinutes = s.durationMinutes, isAddon = false, sortOrder = i
                )
            } + BusinessCatalog.defaultAddons.mapIndexed { i, a ->
                BusinessService(
                    businessId = businessId, code = a.id, name = a.nameEs, description = "",
                    price = a.price, durationMinutes = a.extraMinutes, isAddon = true, sortOrder = i
                )
            }
    }
}

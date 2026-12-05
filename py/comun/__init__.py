"""Código compartido por los microservicios de SGIRI.

No es un servicio: es la librería interna con configuración, acceso a datos,
manejo uniforme de errores, seguridad JWT, paginación, eventos y resiliencia.
Cada servicio la copia en su imagen, pero mantiene su propio proceso, su propia
base de datos y su propio ciclo de despliegue.
"""

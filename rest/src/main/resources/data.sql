-- ============================================================================
-- Datos de ejemplo de la API REST (los mismos 3 del Entregable 2).
-- Solo se insertan si no existen: los cambios que hagas en las pruebas se conservan.
-- Para volver al estado inicial: detén la API y borra la carpeta rest/data/.
-- ============================================================================

INSERT INTO cre_solicitud (I_ID_SOLICITUD, C_DNI, V_NOMBRES, V_APELLIDOS, D_FECHA_NACIMIENTO, V_EMAIL, C_TELEFONO,
                           N_INGRESO_MENSUAL, N_MONTO, I_PLAZO_MESES, C_CUENTA_CCI, V_ESTADO, D_FECHA_REGISTRO,
                           I_SCORE, V_NIVEL_RIESGO, V_OBSERVACION)
SELECT 1001, '71234567', 'María Elena', 'López Torres', DATE '1995-11-02', 'maria.lopez@correo.pe', '987654321',
       4200, 6000, 24, '00219300123456789012', 'EN_REVISION', CURRENT_TIMESTAMP,
       620, 'MEDIO', 'Riesgo medio: requiere revisión del analista'
WHERE NOT EXISTS (SELECT 1 FROM cre_solicitud WHERE cre_solicitud.I_ID_SOLICITUD = 1001);

INSERT INTO cre_solicitud (I_ID_SOLICITUD, C_DNI, V_NOMBRES, V_APELLIDOS, D_FECHA_NACIMIENTO, V_EMAIL, C_TELEFONO,
                           N_INGRESO_MENSUAL, N_MONTO, I_PLAZO_MESES, C_CUENTA_CCI, V_ESTADO, D_FECHA_REGISTRO,
                           I_SCORE, V_NIVEL_RIESGO, V_OBSERVACION)
SELECT 1002, '45678912', 'Juan Carlos', 'Pérez García', DATE '1990-05-14', 'juan.perez@correo.pe', '912345678',
       3500, 8000, 24, '00211012345678901234', 'EN_REVISION', CURRENT_TIMESTAMP,
       780, 'BAJO', 'Monto mayor a S/ 5 000: requiere revisión del analista'
WHERE NOT EXISTS (SELECT 1 FROM cre_solicitud WHERE cre_solicitud.I_ID_SOLICITUD = 1002);

INSERT INTO cre_solicitud (I_ID_SOLICITUD, C_DNI, V_NOMBRES, V_APELLIDOS, D_FECHA_NACIMIENTO, V_EMAIL, C_TELEFONO,
                           N_INGRESO_MENSUAL, N_MONTO, I_PLAZO_MESES, C_CUENTA_CCI, V_ESTADO, D_FECHA_REGISTRO,
                           I_SCORE, V_NIVEL_RIESGO, V_OBSERVACION)
SELECT 1003, '47896541', 'Ana Lucía', 'Quispe Mamani', DATE '1992-07-08', 'ana.quispe@correo.pe', '945612378',
       2800, 3000, 12, '00305500987654321098', 'APROBADA', CURRENT_TIMESTAMP,
       950, 'BAJO', 'Aprobación automática'
WHERE NOT EXISTS (SELECT 1 FROM cre_solicitud WHERE cre_solicitud.I_ID_SOLICITUD = 1003);

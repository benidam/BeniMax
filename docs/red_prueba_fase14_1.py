"""Corta únicamente el tráfico de Firestore en la prueba ADB contra demo-benimax."""

import asyncio


class RedFirestore:
    def __init__(self):
        self.disponible = True
        self.conexiones = set()

    async def reenviar(self, lector, escritor):
        while datos := await lector.read(65536):
            escritor.write(datos)
            await escritor.drain()

    async def firestore(self, cliente, salida_cliente):
        salida_emulador = None
        pareja = None
        try:
            if not self.disponible:
                return
            emulador, salida_emulador = await asyncio.open_connection("127.0.0.1", 18666)
            if not self.disponible:
                return
            pareja = (salida_cliente, salida_emulador)
            self.conexiones.add(pareja)
            tareas = [asyncio.create_task(self.reenviar(cliente, salida_emulador)),
                      asyncio.create_task(self.reenviar(emulador, salida_cliente))]
            _, pendientes = await asyncio.wait(tareas, return_when=asyncio.FIRST_COMPLETED)
            for tarea in pendientes:
                tarea.cancel()
            await asyncio.gather(*tareas, return_exceptions=True)
        except OSError:
            pass
        finally:
            self.conexiones.discard(pareja)
            salida_cliente.close()
            if salida_emulador:
                salida_emulador.close()

    async def control(self, cliente, respuesta):
        try:
            encabezado = await cliente.readuntil(b"\r\n\r\n")
            ruta = encabezado.split(b" ", 2)[1]
            if ruta in (b"/cortar", b"/conectar"):
                self.disponible = ruta == b"/conectar"
                if not self.disponible:
                    for pareja in self.conexiones:
                        for socket in pareja:
                            socket.close()
                estado = b"204 No Content"
            else:
                estado = b"404 Not Found"
            respuesta.write(b"HTTP/1.1 " + estado + b"\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
            await respuesta.drain()
        finally:
            respuesta.close()


async def iniciar():
    red = RedFirestore()
    firestore = await asyncio.start_server(red.firestore, "127.0.0.1", 18668)
    control = await asyncio.start_server(red.control, "127.0.0.1", 18669)
    async with firestore, control:
        await asyncio.gather(firestore.serve_forever(), control.serve_forever())


if __name__ == "__main__":
    asyncio.run(iniciar())

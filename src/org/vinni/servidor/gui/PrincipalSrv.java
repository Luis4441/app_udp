package org.vinni.servidor.gui;

import org.vinni.dto.MiDatagrama;

import javax.swing.*;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PrincipalSrv extends JFrame {

    private final int PORT = 12345;

    private static class ClienteInfo {
        String nombre;
        InetAddress direccion;
        int puerto;

        ClienteInfo(String nombre, InetAddress direccion, int puerto) {
            this.nombre = nombre;
            this.direccion = direccion;
            this.puerto = puerto;
        }

        String clave() {
            return direccion.getHostAddress() + ":" + puerto;
        }
    }

    private final List<ClienteInfo> clientesConectados = new ArrayList<>();
    private int contadorClientes = 0;

    public PrincipalSrv() {
        initComponents();
        this.mensajesTxt.setEditable(false);
    }

    private void initComponents() {
        this.setTitle("Servidor UDP");

        bIniciar = new JButton();
        jLabel1 = new JLabel();
        mensajesTxt = new JTextArea();
        jScrollPane1 = new JScrollPane();

        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        getContentPane().setLayout(null);

        bIniciar.setFont(new java.awt.Font("Segoe UI", 0, 18));
        bIniciar.setText("INICIAR SERVIDOR");
        bIniciar.addActionListener(evt -> iniciar());
        getContentPane().add(bIniciar);
        bIniciar.setBounds(150, 50, 250, 40);

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 14));
        jLabel1.setForeground(new java.awt.Color(204, 0, 0));
        jLabel1.setText("SERVIDOR UDP - MENSAJES PRIVADOS");
        getContentPane().add(jLabel1);
        jLabel1.setBounds(100, 10, 350, 17);

        mensajesTxt.setColumns(25);
        mensajesTxt.setRows(5);
        jScrollPane1.setViewportView(mensajesTxt);
        getContentPane().add(jScrollPane1);
        jScrollPane1.setBounds(20, 150, 500, 120);

        setSize(new java.awt.Dimension(570, 320));
        setLocationRelativeTo(null);
    }

    public void iniciar() {
        log("Servidor UDP iniciado en puerto " + PORT);
        byte[] buf = new byte[1000];

        new Thread(() -> {
            try {
                DatagramSocket socketudp = new DatagramSocket(PORT);
                bIniciar.setEnabled(false);

                while (true) {
                    log("Escuchando...");
                    DatagramPacket dp = new DatagramPacket(buf, buf.length);
                    socketudp.receive(dp);

                    String mensajeRecibido = new String(dp.getData(), 0, dp.getLength()).trim();
                    InetAddress direccionCliente = dp.getAddress();
                    int puertoCliente = dp.getPort();

                    if (mensajeRecibido.startsWith("REGISTRO:")) {
                        registrarCliente(socketudp, direccionCliente, puertoCliente);

                    } else {
                        String nombreEmisor = getNombreCliente(direccionCliente, puertoCliente);

                        if (mensajeRecibido.startsWith("@")) {
                            enviarPrivado(socketudp, mensajeRecibido, nombreEmisor);
                        } else {
                            String mensajeBroadcast = "[" + nombreEmisor + "]: " + mensajeRecibido;
                            log("Broadcast → " + mensajeBroadcast);
                            broadcastATodos(socketudp, mensajeBroadcast);
                        }
                    }
                }

            } catch (SocketException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            } catch (IOException ex) {
                Logger.getLogger(PrincipalSrv.class.getName()).log(Level.SEVERE, null, ex);
            }
        }).start();
    }

    private void registrarCliente(DatagramSocket socket, InetAddress dir, int puerto) throws IOException {
        String clave = dir.getHostAddress() + ":" + puerto;

        boolean yaExiste = clientesConectados.stream()
                .anyMatch(c -> c.clave().equals(clave));

        if (!yaExiste) {
            contadorClientes++;
            String nombre = "Cliente " + contadorClientes;
            clientesConectados.add(new ClienteInfo(nombre, dir, puerto));
            log("Nuevo cliente registrado: " + nombre + " (" + clave + ")");

            DatagramPacket respuesta = MiDatagrama.crearDataG(
                    dir.getHostAddress(), puerto, "ID:" + nombre);
            socket.send(respuesta);

            broadcastATodos(socket, "*** " + nombre + " se ha conectado ***");
        }
    }

    private void enviarPrivado(DatagramSocket socket, String mensajeRecibido, String nombreEmisor) throws IOException {
        ClienteInfo clienteDestino = null;
        String textoMensaje = null;

        // Buscar a qué cliente va dirigido comparando con los nombres registrados
        for (ClienteInfo c : clientesConectados) {
            String prefijo = "@" + c.nombre;
            if (mensajeRecibido.startsWith(prefijo)) {
                clienteDestino = c;
                textoMensaje = mensajeRecibido.substring(prefijo.length()).trim();
                break;
            }
        }

        // Si no encontró al destinatario, avisar al emisor
        if (clienteDestino == null) {
            log("Destinatario no encontrado para: " + mensajeRecibido);
            ClienteInfo emisor = buscarPorNombre(nombreEmisor);
            if (emisor != null) {
                DatagramPacket aviso = MiDatagrama.crearDataG(
                        emisor.direccion.getHostAddress(), emisor.puerto,
                        "[Servidor]: El destinatario no existe o no está conectado");
                socket.send(aviso);
            }
            return;
        }

        // Enviar el mensaje privado solo al destinatario
        String mensajePrivado = "[PRIVADO de " + nombreEmisor + "]: " + textoMensaje;
        DatagramPacket paquete = MiDatagrama.crearDataG(
                clienteDestino.direccion.getHostAddress(),
                clienteDestino.puerto,
                mensajePrivado);
        socket.send(paquete);

        log("Privado: " + nombreEmisor + " → " + clienteDestino.nombre + ": " + textoMensaje);

        // Confirmación al emisor
        ClienteInfo emisor = buscarPorNombre(nombreEmisor);
        if (emisor != null) {
            DatagramPacket confirmacion = MiDatagrama.crearDataG(
                    emisor.direccion.getHostAddress(), emisor.puerto,
                    "[PRIVADO para " + clienteDestino.nombre + "]: " + textoMensaje);
            socket.send(confirmacion);
        }
    }

    private void broadcastATodos(DatagramSocket socket, String mensaje) throws IOException {
        synchronized (clientesConectados) {
            for (ClienteInfo cliente : clientesConectados) {
                DatagramPacket paquete = MiDatagrama.crearDataG(
                        cliente.direccion.getHostAddress(), cliente.puerto, mensaje);
                socket.send(paquete);
            }
        }
        log("Broadcast enviado a " + clientesConectados.size() + " cliente(s)");
    }

    private String getNombreCliente(InetAddress dir, int puerto) {
        String clave = dir.getHostAddress() + ":" + puerto;
        return clientesConectados.stream()
                .filter(c -> c.clave().equals(clave))
                .map(c -> c.nombre)
                .findFirst()
                .orElse("Desconocido");
    }

    private ClienteInfo buscarPorNombre(String nombre) {
        return clientesConectados.stream()
                .filter(c -> c.nombre.equals(nombre))
                .findFirst()
                .orElse(null);
    }

    private void log(String texto) {
        SwingUtilities.invokeLater(() -> mensajesTxt.append(texto + "\n"));
    }

    public static void main(String args[]) {
        java.awt.EventQueue.invokeLater(() -> new PrincipalSrv().setVisible(true));
    }

    private JButton bIniciar;
    private JLabel jLabel1;
    private JTextArea mensajesTxt;
    private JScrollPane jScrollPane1;
}
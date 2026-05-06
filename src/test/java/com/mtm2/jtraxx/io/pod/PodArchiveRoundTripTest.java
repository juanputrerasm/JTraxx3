package com.mtm2.jtraxx.io.pod;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PodArchiveRoundTripTest {
    @Test
    void writesAndReadsBackEntries(@TempDir Path temp) throws Exception {
        Path pod = temp.resolve("synth.pod");
        byte[] payloadA = new byte[] { 1, 2, 3, 4, 5 };
        byte[] payloadB = new byte[] { (byte) 0xFF, 0, 9 };
        new PodArchiveWriter()
                .write(
                        pod,
                        "synthetic",
                        List.of(
                                new PodArchiveWriter.Blob("DATA\\A.BIN", payloadA),
                                new PodArchiveWriter.Blob("B.TXT", payloadB)));

        PodArchive archive = new PodArchiveReader().read(pod);
        assertEquals("synthetic", archive.getComment());
        assertEquals(2, archive.getEntries().size());

        PodArchive.Entry ea = archive.findEntryByTitle("A.BIN").orElseThrow();
        assertArrayEquals(payloadA, archive.getEntryBytes(ea));

        PodArchive.Entry eb = archive.findEntryByTitle("B.TXT").orElseThrow();
        assertArrayEquals(payloadB, archive.getEntryBytes(eb));

        byte[] roundTrip = new PodArchiveWriter().buildBytes(archive.getComment(), archive.getEntries().stream()
                .map(e -> new PodArchiveWriter.Blob(e.name(), archive.getEntryBytes(e)))
                .toList());
        assertArrayEquals(Files.readAllBytes(pod), roundTrip);
    }
}

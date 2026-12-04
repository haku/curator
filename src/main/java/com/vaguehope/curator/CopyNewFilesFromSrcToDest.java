package com.vaguehope.curator;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.filefilter.HiddenFileFilter;
import org.apache.commons.io.filefilter.IOFileFilter;
import org.apache.commons.lang3.ThreadUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vaguehope.curator.data.SrcAndDest;

public class CopyNewFilesFromSrcToDest {

	private static final Logger LOG = LoggerFactory.getLogger(CopyNewFilesFromSrcToDest.class);

	private final File srcDir;
	private final File destDir;
	private final IOFileFilter fileFilter;
	private final Duration inputMinAge;
	private final Duration changeDelay;
	private final FileCopier fileCopier;


	public CopyNewFilesFromSrcToDest(
			final File srcDir,
			final File destDir,
			final IOFileFilter fileFilter,
			final Duration inputMinAge,
			final Duration changeDelay,
			final FileCopier fileCopier) {
		this.srcDir = srcDir;
		this.destDir = destDir;
		this.fileFilter = fileFilter;
		this.inputMinAge = inputMinAge;
		this.changeDelay = changeDelay;
		this.fileCopier = fileCopier;
	}

	public void run() throws IOException {
		Collection<File> srcFiles;
		while (true) {
			srcFiles = FileUtils.listFiles(this.srcDir, HiddenFileFilter.VISIBLE.and(this.fileFilter), HiddenFileFilter.VISIBLE);
			LOG.info("src files: {}", srcFiles.size());

			final Duration age = newestFileAgeMillis(srcFiles);
			if (age.compareTo(this.inputMinAge) > 0) break;

			LOG.info("files changed {} ago, waiting {}...", age, this.changeDelay);
			ThreadUtils.sleepQuietly(this.changeDelay);
		}

		final Collection<SrcAndDest> toCopy = filesToCopy(srcFiles);
		LOG.info("files to copy: {}", toCopy.size());
		for (final SrcAndDest sd : toCopy) {
			this.fileCopier.copy(sd);
		}
	}

	private static Duration newestFileAgeMillis(final Collection<File> files) {
		if (files.size() < 1) return Duration.ofDays(1);

		final File file;
		if (files.size() == 1) {
			file = files.iterator().next();
		}
		else {
			file = files.stream().reduce(null, (a, b) -> b.lastModified() > a.lastModified() ? b : a);
		}

		return Duration.ofMillis(System.currentTimeMillis() - file.lastModified());
	}

	private Collection<SrcAndDest> filesToCopy(final Collection<File> srcFiles) {
		final Path srcPath = this.srcDir.toPath();
		final Path destPath = this.destDir.toPath();

		final Collection<SrcAndDest> ret = new ArrayList<>();
		for (final File srcf : srcFiles) {
			final Path relf = srcPath.relativize(srcf.toPath());
			final File destf = destPath.resolve(relf).toFile();
			if (!destf.exists()
					|| srcf.lastModified() != destf.lastModified()
					|| srcf.length() != destf.length()) {
				ret.add(new SrcAndDest(srcf, destf));
			}
		}
		return ret;
	}

}

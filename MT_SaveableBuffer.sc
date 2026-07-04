MT_SaveableBuffer : Buffer {
	const secondsBetweenChecks = 5;
	var <diskPath, <b, serverMatchesDisk = false, diskHash, task;

	*new {
		arg server, numFrames, numChannels, bufnum;
		^super.new.new(server, numFrames, numChannels, bufnum);
	}

	new {
		arg server, numFrames, numChannels, bufnum;
		this.freePrivateBuffer;

		b = Buffer(server, numFrames, numChannels, bufnum);
	}

	*read {
		arg server, path, startFrame = 0, numFrames = -1, action, bufnum;
		^super.new.read(server, path, startFrame, numFrames, action, bufnum);
	}

	read {
		arg server, path, startFrame = 0, numFrames = -1, action, bufnum;
		this.freePrivateBuffer;

		b = Buffer.read(server,path,startFrame,numFrames,{
			diskPath = path;
			this.startCheckingForMatch;
			action.(this);
		},bufnum);
	}

	*alloc {
		arg server,numFrames,numChannels = 1,completionMessage,bufnum;
		^super.new.alloc(server,numFrames,numChannels,completionMessage,bufnum);
	}

	alloc {
		arg server,numFrames,numChannels = 1,completionMessage,bufnum;
		this.freePrivateBuffer;

		b = Buffer.alloc(server,numFrames,numChannels,completionMessage,bufnum);
	}

	free {
		this.freePrivateBuffer;
		this.stopTask;
	}

	stopTask {
		task !? _.stop;
	}

	save {
		if(serverMatchesDisk){
			"% server and disk match, just returning existing path: %".format(thisMethod,diskPath).postln;
			^diskPath;
		}{
			diskPath = PathName.tmp+/+"%_%.wav".format(Date.localtime.stamp,UniqueID.next);
			"% server and disk do not match, returning new path: %".format(thisMethod,diskPath).postln;
			b.write(diskPath,"wav","int24");
			this.startCheckingForMatch;
			^diskPath;
		}
	}

	load {
		arg path;
		this.freePrivateBuffer;

		b = Buffer.read(server,path,action:{
			diskPath = path;
			this.startCheckingForMatch;
		});
	}

	hashArray {
		arg arr;
		^arr.collect{arg v; v.hash}.sum;
	}

	startCheckingForMatch {

		this.stopTask;

		task = Task{
			var sf, diskFA;

			secondsBetweenChecks.wait;

			serverMatchesDisk = true;

			sf = SoundFile.openRead(diskPath);
			diskFA = FloatArray.newClear(sf.numChannels*sf.numFrames);
			sf.readData(diskFA);
			sf.close;

			diskHash = this.hashArray(diskFA);

			inf.do{

				b.loadToFloatArray(action:{
					arg serverFA;

					serverMatchesDisk = this.hashArray(serverFA) == diskHash;

					if(serverMatchesDisk.not){this.stopTask}

				});

				secondsBetweenChecks.wait;
			}
		}.play;
	}

	freePrivateBuffer {
		b !? _.free;
	}
}
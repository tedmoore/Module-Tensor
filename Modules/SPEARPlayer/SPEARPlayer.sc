SPEARPlayer : MT_Module {

	var cb, synth, buf;

	*txt_to_buf {
		arg filepath;
		var datafile = CSVFileReader.readInterpret(filepath,false,false,delimiter:$ ,startRow:5);
		var nChans = 0;
		var nFrames = datafile.shape[0];
		var amps, freqs, available, previous_set = Set.new, current_set = Set.new, ids, combined_data;

		datafile.do{
			arg line;
			nChans = max(line[1],nChans);
		};

		available = true.dup(nChans);

		amps = Array.fill(nFrames+2,{Array.fill(nChans,{0})});
		freqs = Array.fill(nFrames+2,{Array.fill(nChans,{0})});
		ids = Dictionary.new;

		datafile.do{
			arg line, line_i;
			line_i = line_i + 1;
			current_set.clear;
			line[2..].clump(3).do{
				arg partial;
				var id = partial[0];
				var freq = partial[1];
				var amp = partial[2];
				var chan_i;

				if(previous_set.includes(id),{
					chan_i = ids[id];
				},{
					chan_i = available.indexOf(true);
					if(chan_i.isNil,{
						freqs = freqs.collect{
							arg frame;
							frame ++ [0];
						};
						amps = amps.collect{
							arg frame;
							frame ++ [0];
						};
						available = available ++ [false];
						chan_i = available.size - 1;
					});
				});

				freqs[line_i][chan_i] = freq;
				amps[line_i][chan_i] = amp;
				available[chan_i] = false;
				ids[id] = chan_i;
				current_set = current_set.add(id);
			};

			(previous_set - current_set).do{
				arg id;
				var chan_i = ids[id];
				amps[line_i][chan_i] = 0;
				available[chan_i] = true;
			};

			previous_set = current_set.copy;
			"--------------- percent complete: %".format(line_i/datafile.size).postln;
		};

		combined_data = freqs.collect{
			arg fqs, i;
			fqs ++ amps[i];
		};

		Server.default.waitForBoot{
			var buf, pn, path;

			"num frames:   %".format(amps.size).postln;
			"num channels: %".format(amps[0].size * 2).postln;

			buf = Buffer.loadCollection(Server.default,combined_data.flat,amps[0].size * 2);
			pn = PathName(filepath);
			path = pn.pathOnly+/+"%_scspear.wav".format(pn.fileNameWithoutExtension);

			Server.default.sync;

			buf.postln;

			// over writing!
			if(File.exists(path)){ File.delete(path) };

			buf.write(path,"wav","float");
			Server.default.sync;
			"% complete: %".format(thisMethod,path).postln;
		}
	}

	loadFile {
		arg fp, outBus, group,action;
		var ext;
		ext = PathName(fp).extension;
		if(ext == "wav",{
			Buffer.read(group.server,fp,action:{
				arg b;
				buf = b;
				this.makeSynth(buf,outBus,group,action);
			});
		},{
			"this is not a valid file".warn;
			action.value(this);
		});
	}

	makeSynth {
		arg buf, outBus, group, action;
		var amps_start = (buf.numChannels / 2).asInteger;

		synth !? _.free;

		synth = SynthDef(\cm_spearPlayer2,{
			arg c_b, out_bus, gate = 1, pauseGate = 1;
			var freqs, amps, data;
			var sig, phs, ampmul;
			var rate, freqMul, freqAdd, specTilt, reverse, vol, midiDevFreq, midiDevAmt, volDevAmt, volDevFreq;

			//0     1        2        3         4        5    6            7           8          9
			# rate, freqMul, freqAdd, specTilt, reverse, vol, midiDevFreq, midiDevAmt, volDevAmt, volDevFreq = In.kr(c_b,10);

			phs = Phasor.kr(0,rate * 0.1 * (reverse - 0.5) * -2,0,buf.numFrames);

			data = BufRd.kr(buf.numChannels,buf,phs,1,4);

			freqs = data[0..(amps_start-1)];
			freqs = freqs * LFDNoise3.kr(midiDevFreq.dup(freqs.numChannels),midiDevAmt).midiratio;
			amps = data[amps_start..];

			ampmul = Sanitize.kr((freqs + 1.1).log * 0.02);
			amps = (SelectX.kr(specTilt,[amps,ampmul]) * vol.dbamp).clip(0,1);
			sig = SinOsc.ar((freqs * freqMul * [1,0.5]) + freqAdd).flat;
			amps = amps * LFDNoise1.kr(volDevFreq.dup(freqs.numChannels)).linlin(-1,1,-1 * volDevAmt,0).dbamp;

			sig = sig * amps;

			sig = sig.scramble;
			sig = Splay.ar(sig);
			sig = Compander.ar(sig,sig,-10.dbamp,1,4.reciprocal);

			sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),gate,doneAction:2);
			sig = sig * EnvGen.kr(Env.asr(0.03,1,0.03),pauseGate,doneAction:1);
			Out.ar(out_bus,sig);
		}).play(group,[
			\out_bus,outBus,
			\c_b,cb
		]);

		action.value(this);
	}

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server,10);

		// don't make synth on this one because it needs to happen after
		// the buffer is loaded to know how many channels it is

		MT_OpenDialogButton(
			parent: this,
			identifier: \load,
			state: ["Load"],
			okFunc: {
				arg path;
				this.loadFile(path,outBus_,target);
			},
			cancelFunc: {
				"% load cancelled".format(thisMethod).warn;
			},
			multipleSelection: false,
			defaultPath: nil
		);

		MT_Toggle(
			parent: this,
			identifier: \reverse,
			states: [["Forward",Color.black,Color.cyan],["Reverse",Color.black,Color.yellow]],
			action: nil,
			synthParamTarget: SynthParamTarget(cb.subBus(4),synth)
		);

		this.addSlider(
			label: \rate,
			controlSpec: ControlSpec(0.05,2,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(0),synth)
		);

		this.addSlider(
			label: \freqMul,
			controlSpec: ControlSpec(0.5,2,\exp),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(1),synth)
		);

		this.addSlider(
			label: \freqAdd,
			controlSpec: ControlSpec(-500,500),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(2),synth)
		);

		this.addSlider(
			label: \specTilt,
			controlSpec: ControlSpec(0.0,1.0,\lin),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(3),synth)
		);

		this.addSlider(
			label: \vol,
			controlSpec: ControlSpec(-40,40),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(5),synth)
		);

		this.addSlider(
			label: \midiDevFreq,
			controlSpec: ControlSpec(0.01,10,\exp),
			action: nil,
			initVal: 0.1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(6),synth)
		);

		this.addSlider(
			label: \midiDevAmt,
			controlSpec: ControlSpec(0,12),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(7),synth)
		);

		this.addSlider(
			label: \volDevFreq,
			controlSpec: ControlSpec(0.01,10),
			action: nil,
			initVal: 1,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(9),synth)
		);

		this.addSlider(
			label: \volDevAmt,
			controlSpec: ControlSpec(0,80),
			action: nil,
			initVal: 0,
			initAction: true,
			synthParamTarget: SynthParamTarget(cb.subBus(8),synth)
		);

		this.finishGUI;

		action.value(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth !? _.set(\gate,0);
		win.close;
		cb.free;
		buf !? _.free;
	}

	run {
		arg bool;
		if(bool && synth.notNil){ synth.run(true) };
		if(synth.notNil){ synth.set(\pauseGate,bool.asInteger) };
	}
}
